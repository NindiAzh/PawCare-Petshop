package com.budiluhur.petshop.frontend.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.PaymentResponse;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import com.budiluhur.petshop.frontend.model.CustomerResponse;
import com.budiluhur.petshop.frontend.model.GroomingBookingForm;
import com.budiluhur.petshop.frontend.model.GroomingBookingResponse;
import com.budiluhur.petshop.frontend.model.GroomingServiceResponse;
import com.budiluhur.petshop.frontend.process.CustomerProcess;
import com.budiluhur.petshop.frontend.process.GroomingBookingProcess;
import com.budiluhur.petshop.frontend.process.GroomingServiceProcess;
import com.budiluhur.petshop.frontend.process.GuestBookingProcess;
import com.budiluhur.petshop.frontend.process.GuestBookingProcess.AvailableSlot;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/bookings")
public class AdminBookingController {

    private static final String LIST = "admin/bookings/list";
    private static final String FORM = "admin/bookings/form";
    private static final String DETAIL = "admin/bookings/detail";
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");
    private static final Set<String> TARGET_STATUSES =
            Set.of("CONFIRMED", "COMPLETED", "CANCELLED");

    private final GroomingBookingProcess bookingProcess;
    private final CustomerProcess customerProcess;
    private final GroomingServiceProcess serviceProcess;
    private final GuestBookingProcess guestBookingProcess;
    private final PaymentProcess payments;

    public AdminBookingController(GroomingBookingProcess bookingProcess,
            CustomerProcess customerProcess, GroomingServiceProcess serviceProcess,
            GuestBookingProcess guestBookingProcess, PaymentProcess payments) {
        this.payments = payments;
        this.bookingProcess = bookingProcess;
        this.customerProcess = customerProcess;
        this.serviceProcess = serviceProcess;
        this.guestBookingProcess = guestBookingProcess;
    }

    @InitBinder("bookingForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("customerId", "serviceId", "petName", "petType",
                "bookingDate", "slotCode", "notes", "customerEmail");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ModelAttribute
    public void defaults(Model model, HttpServletResponse response) {
        model.addAttribute("payment", null);
        response.setHeader("Cache-Control", "no-store");
    }

    @GetMapping
    public String list(Model model, HttpServletResponse response) {
        model.addAttribute("bookings", List.of());
        model.addAttribute("loadFailed", false);
        try {
            model.addAttribute("bookings", bookingProcess.getAllBookings());
        } catch (RestClientException ex) {
            model.addAttribute("loadFailed", true);
            model.addAttribute("errorMessage",
                    "Daftar booking belum dapat dimuat. Pastikan backend berjalan, lalu coba lagi.");
            response.setStatus(502);
        }
        return LIST;
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Long id, Model model,
            HttpServletResponse response) {
        try {
            try { model.addAttribute("payment", payments.getAdmin("BOOKING", id)); }
            catch (RestClientResponseException ex) { if (ex.getStatusCode().value() != 404) throw ex; }
            model.addAttribute("booking", bookingProcess.getBookingById(id));
        } catch (RestClientException ex) {
            return readError(ex, model, response);
        }
        return DETAIL;
    }

    @GetMapping("/add")
    public String addForm(
            @RequestParam(name = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model, HttpServletResponse response) {
        GroomingBookingForm form = new GroomingBookingForm();
        form.setBookingDate(date == null ? LocalDate.now(ZONE) : date);
        model.addAttribute("bookingForm", form);
        prepareForm(model, null);
        loadOptions(form, null, model, response);
        return FORM;
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable("id") Long id,
            @RequestParam(name = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model, HttpServletResponse response) {
        try {
            GroomingBookingResponse booking = bookingProcess.getBookingById(id);
            if (!booking.canEdit()) return cannotEdit(booking, model, response);
            GroomingBookingForm form = toForm(booking);
            if (date != null && !date.equals(form.getBookingDate())) {
                form.setBookingDate(date);
                form.setSlotCode(null);
            }
            model.addAttribute("bookingForm", form);
            prepareForm(model, id);
            loadOptions(form, booking, model, response);
            return FORM;
        } catch (RestClientException ex) {
            return readError(ex, model, response);
        }
    }

    @PostMapping("/add")
    public String add(@Valid @ModelAttribute("bookingForm") GroomingBookingForm form,
            BindingResult errors, Model model, HttpServletResponse response,
            RedirectAttributes redirect) {
        return save(null, null, form, errors, model, response, redirect);
    }

    @PostMapping("/edit/{id}")
    public String edit(@PathVariable("id") Long id,
            @Valid @ModelAttribute("bookingForm") GroomingBookingForm form,
            BindingResult errors, Model model, HttpServletResponse response,
            RedirectAttributes redirect) {
        try {
            GroomingBookingResponse original = bookingProcess.getBookingById(id);
            if (!original.canEdit()) return cannotEdit(original, model, response);
            return save(id, original, form, errors, model, response, redirect);
        } catch (RestClientException ex) {
            return readError(ex, model, response);
        }
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable("id") Long id,
            @RequestParam("status") String status, RedirectAttributes redirect) {
        if (id <= 0 || !TARGET_STATUSES.contains(status)) {
            redirect.addFlashAttribute("errorMessage", "Pilihan status booking tidak valid.");
            return "redirect:/admin/bookings";
        }
        try {
            bookingProcess.updateStatus(id, status);
            redirect.addFlashAttribute("successMessage", "Status booking berhasil diperbarui.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", mutationMessage(ex));
        }
        return "redirect:/admin/bookings/" + id;
    }

    @GetMapping("/{id}/payment-status")
    @ResponseBody
    public ResponseEntity<PaymentResponse> paymentStatus(@PathVariable("id") Long id) {
        try { return ResponseEntity.ok(payments.getAdmin("BOOKING", id)); }
        catch (RestClientResponseException ex) { return ResponseEntity.status(ex.getStatusCode()).build(); }
        catch (RestClientException ex) { return ResponseEntity.status(502).build(); }
    }

    @PostMapping("/{id}/pay-qr")
    public String payQr(@PathVariable("id") Long id,
            @RequestParam("paymentNumber") String number, RedirectAttributes redirect) {
        try {
            PaymentResponse payment = payments.payAdmin("BOOKING", id, number);
            redirect.addFlashAttribute("PAID".equals(payment.status()) ? "successMessage" : "errorMessage",
                    "PAID".equals(payment.status()) ? "Pembayaran tercatat. Slot grooming terkonfirmasi."
                            : "Waktu pembayaran habis. Silakan buat booking baru.");
        } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", mutationMessage(ex)); }
        return "redirect:/admin/bookings/" + id;
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable("id") Long id, RedirectAttributes redirect) {
        if (id <= 0) {
            redirect.addFlashAttribute("errorMessage", "ID booking tidak valid.");
            return "redirect:/admin/bookings";
        }
        try {
            bookingProcess.deleteBooking(id);
            redirect.addFlashAttribute("successMessage", "Booking berhasil dihapus.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", mutationMessage(ex));
        }
        return "redirect:/admin/bookings";
    }

    private String save(Long id, GroomingBookingResponse original,
            GroomingBookingForm form, BindingResult errors, Model model,
            HttpServletResponse response, RedirectAttributes redirect) {
        prepareForm(model, id);
        Options options = loadOptions(form, original, model, response);
        if (options == null) {
            addFieldErrors(errors, model);
            return FORM;
        }
        validateChoices(form, options, errors);
        if (errors.hasErrors()) {
            addFieldErrors(errors, model);
            response.setStatus(400);
            return FORM;
        }
        try {
            GroomingBookingResponse saved = id == null
                    ? bookingProcess.addBooking(form)
                    : bookingProcess.updateBooking(id, form);
            if ("EXPIRED".equals(saved.paymentStatus())) redirect.addFlashAttribute("errorMessage", "Waktu pembayaran habis. Booking dibatalkan dan slot kembali tersedia.");
            else redirect.addFlashAttribute("successMessage", id == null
                    ? "Booking dibuat. Lanjutkan pembayaran untuk memastikan slot." : "Booking berhasil diperbarui.");
            return "redirect:/admin/bookings/" + saved.id();
        } catch (RestClientException ex) {
            boolean rejected = definiteRejection(ex);
            errors.reject("booking.save", mutationMessage(ex));
            model.addAttribute("saveUncertain", !rejected);
            response.setStatus(rejected ? 400 : 502);
            addFieldErrors(errors, model);
            return FORM;
        }
    }

    private Options loadOptions(GroomingBookingForm form,
            GroomingBookingResponse original, Model model, HttpServletResponse response) {
        model.addAttribute("customers", List.of());
        model.addAttribute("services", List.of());
        model.addAttribute("slots", List.of());
        model.addAttribute("optionsAvailable", false);
        try {
            List<CustomerResponse> customers = customerProcess.getAllCustomers().stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActive())).toList();
            List<GroomingServiceResponse> services = serviceProcess.getAllServices().stream()
                    .filter(s -> Boolean.TRUE.equals(s.getActive())).toList();
            model.addAttribute("customers", customers);
            model.addAttribute("services", services);
            List<AvailableSlot> slots = List.of();
            LocalDate date = form.getBookingDate();
            if (validDate(date)) {
                slots = guestBookingProcess.getAvailableSlots(date).stream().map(slot -> {
                    boolean ownSlot = original != null
                            && date.equals(original.bookingDate())
                            && slot.slotCode().equals(original.slotCode());
                    LocalTime start = LocalTime.parse(slot.slotCode(),
                            DateTimeFormatter.ofPattern("HHmm"));
                    boolean future = date.atTime(start).isAfter(LocalDateTime.now(ZONE));
                    return new AvailableSlot(slot.slotCode(), slot.label(),
                            future && (slot.available() || ownSlot), slot.reason(), slot.closed());
                }).toList();
            }
            model.addAttribute("slots", slots);
            model.addAttribute("optionsAvailable", !customers.isEmpty() && !services.isEmpty());
            return new Options(customers, services, slots);
        } catch (RestClientException ex) {
            response.setStatus(502);
            model.addAttribute("errorMessage",
                    "Pilihan pelanggan, layanan, atau slot gagal dimuat. Muat ulang sebelum menyimpan.");
            return null;
        }
    }

    private void validateChoices(GroomingBookingForm form, Options options,
            BindingResult errors) {
        if (!errors.hasFieldErrors("bookingDate") && !validDate(form.getBookingDate())) {
            errors.rejectValue("bookingDate", "booking.date", "Tanggal tidak boleh sebelum hari ini.");
        }
        if (!errors.hasFieldErrors("customerId") && options.customers().stream()
                .noneMatch(c -> c.getId().equals(form.getCustomerId()))) {
            errors.rejectValue("customerId", "booking.customer", "Pilih pelanggan aktif dari daftar.");
        }
        GroomingServiceResponse service = options.services().stream()
                .filter(s -> s.getId().equals(form.getServiceId())).findFirst().orElse(null);
        if (!errors.hasFieldErrors("serviceId") && service == null) {
            errors.rejectValue("serviceId", "booking.service", "Pilih layanan aktif dari daftar.");
        }
        if (service != null && !errors.hasFieldErrors("petType")
                && !"BOTH".equals(service.getPetType())
                && !service.getPetType().equals(form.getPetType())) {
            errors.rejectValue("petType", "booking.petType", "Jenis hewan tidak sesuai layanan yang dipilih.");
        }
        if (!errors.hasFieldErrors("slotCode") && !errors.hasFieldErrors("bookingDate")
                && options.slots().stream().noneMatch(s -> s.slotCode().equals(form.getSlotCode())
                        && Boolean.TRUE.equals(s.available()))) {
            errors.rejectValue("slotCode", "booking.slot", "Slot tidak tersedia. Pilih jam atau tanggal lain.");
        }
    }

    private void prepareForm(Model model, Long id) {
        model.addAttribute("editMode", id != null);
        model.addAttribute("bookingId", id);
        model.addAttribute("todayDate", LocalDate.now(ZONE));
        model.addAttribute("fieldErrors", Map.of());
        model.addAttribute("saveUncertain", false);
    }

    private void addFieldErrors(BindingResult errors, Model model) {
        Map<String, String> messages = new LinkedHashMap<>();
        errors.getFieldErrors().forEach(error -> messages.putIfAbsent(error.getField(),
                error.isBindingFailure() ? "Pilih nilai yang valid dari formulir."
                        : error.getDefaultMessage()));
        model.addAttribute("fieldErrors", messages);
    }

    private GroomingBookingForm toForm(GroomingBookingResponse booking) {
        GroomingBookingForm form = new GroomingBookingForm();
        form.setCustomerId(booking.customerId());
        form.setCustomerEmail(booking.customerEmail());
        form.setServiceId(booking.serviceId());
        form.setPetName(booking.petName());
        form.setPetType(booking.petType());
        form.setBookingDate(booking.bookingDate());
        form.setSlotCode(booking.slotCode());
        form.setNotes(booking.notes());
        return form;
    }

    private boolean validDate(LocalDate date) {
        return date != null && !date.isBefore(LocalDate.now(ZONE)) && date.getYear() <= 9999;
    }

    private String cannotEdit(GroomingBookingResponse booking, Model model,
            HttpServletResponse response) {
        model.addAttribute("booking", booking);
        model.addAttribute("errorMessage", "Hanya booking yang menunggu konfirmasi dapat diedit.");
        response.setStatus(409);
        return DETAIL;
    }

    private String readError(RestClientException ex, Model model,
            HttpServletResponse response) {
        model.addAttribute("booking", null);
        if (definiteRejection(ex)) {
            RestClientResponseException rest = (RestClientResponseException) ex;
            response.setStatus(rest.getStatusCode().value());
            model.addAttribute("errorMessage", rest.getStatusCode().value() == 404
                    ? "Booking tidak ditemukan. Periksa kembali daftar booking."
                    : mutationMessage(ex));
        } else {
            response.setStatus(502);
            model.addAttribute("errorMessage",
                    "Detail booking belum dapat dimuat. Pastikan backend berjalan, lalu coba lagi.");
        }
        return DETAIL;
    }

    private boolean definiteRejection(RestClientException ex) {
        if (!(ex instanceof RestClientResponseException rest)) return false;
        return Set.of(400, 401, 403, 404, 409, 422).contains(rest.getStatusCode().value());
    }

    private String mutationMessage(RestClientException ex) {
        if (definiteRejection(ex)) {
            RestClientResponseException rest = (RestClientResponseException) ex;
            try {
                ApiResponse<Object> body = rest.getResponseBodyAs(
                        new ParameterizedTypeReference<ApiResponse<Object>>() { });
                if (body != null && body.status() != null
                        && Integer.valueOf(rest.getStatusCode().value()).equals(body.status().responseCode())
                        && body.status().responseMessage() != null
                        && !body.status().responseMessage().isBlank()) {
                    return body.status().responseMessage();
                }
            } catch (RuntimeException ignored) {
                // Gunakan pesan umum bila respons error bukan envelope API.
            }
            return "Perubahan ditolak backend. Periksa data dan status booking, lalu coba lagi.";
        }
        return "Hasil perubahan belum dapat dipastikan. Periksa daftar dan detail booking sebelum mencoba lagi.";
    }

    private record Options(List<CustomerResponse> customers,
            List<GroomingServiceResponse> services, List<AvailableSlot> slots) { }
}