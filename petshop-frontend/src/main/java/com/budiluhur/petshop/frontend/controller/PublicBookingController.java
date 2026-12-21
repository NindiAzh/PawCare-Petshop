package com.budiluhur.petshop.frontend.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.GroomingServiceResponse;
import com.budiluhur.petshop.frontend.model.GuestBookingForm;
import com.budiluhur.petshop.frontend.process.GroomingServiceProcess;
import com.budiluhur.petshop.frontend.process.GuestBookingProcess;
import com.budiluhur.petshop.frontend.process.PaymentProcess;
import com.budiluhur.petshop.frontend.model.PaymentResponse;
import com.budiluhur.petshop.frontend.process.GuestBookingProcess.AvailableSlot;
import com.budiluhur.petshop.frontend.process.GuestBookingProcess.BookingReceipt;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/booking/grooming")
public class PublicBookingController {

    private static final String VIEW = "public/booking";
    private static final String TOKEN = "pawcare.booking.token";
    private static final String COMPLETED_TOKEN = "pawcare.booking.completedToken";
    private static final String RECEIPT = "pawcare.booking.receipt";
    private static final String OWNED = "pawcare.booking.owned";
    private static final String PENDING = "pawcare.booking.pendingForm";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

    private final GroomingServiceProcess serviceProcess;
    private final GuestBookingProcess bookingProcess;
    private final PaymentProcess payments;

    public PublicBookingController(GroomingServiceProcess serviceProcess,
            GuestBookingProcess bookingProcess, PaymentProcess payments) {
        this.serviceProcess = serviceProcess;
        this.bookingProcess = bookingProcess;
        this.payments = payments;
    }

    @ModelAttribute
    public void preventCaching(HttpServletResponse response, Model model) {
        model.addAttribute("payment", null);
        model.addAttribute("formVisible", true);
        model.addAttribute("receipt", null);
        model.addAttribute("saveUncertain", false);
        response.setHeader("Cache-Control", "no-store");
    }

    @InitBinder("bookingForm")
    public void configureBinder(WebDataBinder binder) {
        binder.setAllowedFields("customerName", "customerPhone", "customerEmail", "serviceId",
                "petName", "petType", "bookingDate", "slotCode", "notes");
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String showForm(@RequestParam(name = "serviceId", defaultValue = "") String serviceId,
            Model model, HttpSession session, HttpServletResponse response) {
        GuestBookingForm form = session.getAttribute(PENDING) instanceof GuestBookingForm pending ? copy(pending) : new GuestBookingForm();
        if (form.getBookingDate() == null) form.setBookingDate(LocalDate.now(ZONE).plusDays(1));
        Choices choices = prepare(form, model, session, response);

        if (!serviceId.isBlank() && choices.loaded()) {
            try {
                long id = Long.parseLong(serviceId);
                GroomingServiceResponse selected = choices.services().stream()
                        .filter(service -> service.getId() == id)
                        .findFirst().orElseThrow(IllegalArgumentException::new);
                form.setServiceId(id);
                if (!"BOTH".equals(selected.getPetType())) {
                    form.setPetType(selected.getPetType());
                }
            } catch (IllegalArgumentException ex) {
                response.setStatus(400);
                model.addAttribute("errorMessage",
                        "Layanan tersebut belum bisa dipesan. Pilih layanan lain.");
            }
        }
        return VIEW;
    }

    @PostMapping(params = "action=slots")
    public String checkSlots(@ModelAttribute("bookingForm") GuestBookingForm form,
            BindingResult errors, @RequestParam(name = "token", defaultValue = "") String token,
            Model model, HttpSession session, HttpServletResponse response) {
        synchronized (session) {
            if (!validToken(session, token)) {
                return expiredForm(form, model, session, response);
            }
            validateDate(form, errors);
            form.setSlotCode(null);
            prepare(form, model, session, response);
            if (errors.hasErrors()) {
                response.setStatus(400);
            }
            return VIEW;
        }
    }

    @PostMapping(params = "action=book")
    public String submitBooking(
            @Valid @ModelAttribute("bookingForm") GuestBookingForm form,
            BindingResult errors, @RequestParam(name = "token", defaultValue = "") String token,
            Model model, HttpSession session, HttpServletResponse response,
            RedirectAttributes redirectAttributes) {

        synchronized (session) {
            if (!token.isBlank() && token.equals(session.getAttribute(COMPLETED_TOKEN))
                    && session.getAttribute(RECEIPT) instanceof BookingReceipt) {
                return "redirect:/booking/grooming/success";
            }
            if (!validToken(session, token)) {
                return expiredForm(form, model, session, response);
            }

            if (session.getAttribute(PENDING) instanceof GuestBookingForm) {
                prepare(form, model, session, response);
                model.addAttribute("errorMessage", "Periksa hasil booking sebelumnya sebelum membuat booking baru.");
                response.setStatus(409);
                return VIEW;
            }
            validateDate(form, errors);
            Choices choices = prepare(form, model, session, response);
            if (!choices.loaded()) {
                return VIEW;
            }

            GroomingServiceResponse selected = choices.services().stream()
                    .filter(service -> service.getId().equals(form.getServiceId()))
                    .findFirst().orElse(null);
            if (selected == null && !errors.hasFieldErrors("serviceId")) {
                errors.rejectValue("serviceId", "unavailable", "Pilih layanan yang tersedia.");
            } else if (selected != null && !errors.hasFieldErrors("petType")
                    && !"BOTH".equals(selected.getPetType())
                    && !selected.getPetType().equals(form.getPetType())) {
                errors.rejectValue("petType", "incompatible",
                        "Jenis hewan belum sesuai dengan layanan yang dipilih.");
            }
            if (!errors.hasFieldErrors("bookingDate")
                    && !errors.hasFieldErrors("slotCode")
                    && choices.slots().stream().noneMatch(slot ->
                            slot.slotCode().equals(form.getSlotCode()) && slot.available())) {
                errors.rejectValue("slotCode", "unavailable",
                        "Slot tidak tersedia. Pilih slot atau tanggal lain.");
            }
            if (errors.hasErrors()) {
                response.setStatus(400);
                return VIEW;
            }

            try {
                session.setAttribute(PENDING, copy(form));
                BookingReceipt receipt = bookingProcess.addBooking(form, token);
                return remember(receipt, token, session);
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() == 400
                        || ex.getStatusCode().value() == 409) {
                    session.removeAttribute(PENDING);
                    prepare(form, model, session, response);
                    response.setStatus(400);
                    model.addAttribute("errorMessage", backendMessage(ex));
                    return VIEW;
                }
            } catch (RestClientException ex) {
                // Tidak mengulang POST karena hasil penyimpanan belum diketahui.
            }
            response.setStatus(502);
            model.addAttribute("saveUncertain", true);
            model.addAttribute("bookingDisabled", true);
            model.addAttribute("errorMessage", "Hasil booking belum dapat dipastikan. Klik Periksa booking untuk mengambil hasil permintaan yang sama.");
            return VIEW;
        }
    }

    @GetMapping("/success")
    public String showSuccess(HttpSession session) {
        if (!(session.getAttribute(RECEIPT) instanceof BookingReceipt receipt)) return "redirect:/booking/grooming";
        return "redirect:/booking/grooming/" + receipt.id();
    }

    @PostMapping("/recover")
    public String recover(Model model, HttpSession session, HttpServletResponse response) {
        synchronized (session) {
            if (!(session.getAttribute(PENDING) instanceof GuestBookingForm form)
                    || !(session.getAttribute(TOKEN) instanceof String token)) return "redirect:/booking/grooming";
            try {
                BookingReceipt receipt;
                try { receipt = bookingProcess.findByToken(token); }
                catch (RestClientResponseException ex) {
                    if (ex.getStatusCode().value() != 404) throw ex;
                    receipt = bookingProcess.addBooking(form, token);
                }
                return remember(receipt, token, session);
            } catch (RestClientException ex) {
                if (ex instanceof RestClientResponseException rest && Set.of(400, 409, 410, 422).contains(rest.getStatusCode().value()))
                    session.removeAttribute(PENDING);
                prepare(form, model, session, response);
                response.setStatus(502);
                model.addAttribute("errorMessage", OrderUiErrors.message(ex));
                return VIEW;
            }
        }
    }

    @GetMapping("/{id}")
    public String receipt(@PathVariable("id") Long id, Model model, HttpSession session, HttpServletResponse response) {
        model.addAttribute("formVisible", false);
        model.addAttribute("receipt", null);
        String token = ownerToken(session, id);
        if (token == null) {
            response.setStatus(404);
            model.addAttribute("errorMessage", "Booking tidak tersedia pada sesi browser ini.");
            return VIEW;
        }
        try {
            model.addAttribute("payment", payments.getBooking(id, token));
            model.addAttribute("receipt", bookingProcess.getBooking(id, token));
        } catch (RestClientException ex) {
            response.setStatus(OrderUiErrors.readStatus(ex));
            model.addAttribute("errorMessage", OrderUiErrors.message(ex));
        }
        return VIEW;
    }

    @GetMapping("/{id}/payment-status")
    @ResponseBody
    public ResponseEntity<?> paymentStatus(@PathVariable("id") Long id, HttpSession session) {
        String token = ownerToken(session, id);
        if (token == null) return ResponseEntity.status(404).body(Map.of("message", "Sesi booking tidak ditemukan."));
        try { return ResponseEntity.ok(payments.getBooking(id, token)); }
        catch (RestClientException ex) { return ResponseEntity.status(OrderUiErrors.readStatus(ex)).body(Map.of("message", OrderUiErrors.message(ex))); }
    }

    @PostMapping("/{id}/payment")
    public String pay(@PathVariable("id") Long id, @RequestParam("paymentNumber") String number,
            HttpSession session, RedirectAttributes redirect) {
        String token = ownerToken(session, id);
        if (token == null) redirect.addFlashAttribute("errorMessage", "Booking tidak tersedia pada sesi ini.");
        else try {
            PaymentResponse result = payments.payBooking(id, token, number);
            redirect.addFlashAttribute("PAID".equals(result.status()) ? "successMessage" : "errorMessage",
                    "PAID".equals(result.status()) ? "Pembayaran selesai. Slot grooming sudah dikonfirmasi."
                            : "Waktu pembayaran habis. Pilih kembali jadwal yang tersedia.");
        } catch (RestClientException ex) { redirect.addFlashAttribute("errorMessage", OrderUiErrors.message(ex)); }
        return "redirect:/booking/grooming/" + id;
    }

    @GetMapping("/slots")
    @ResponseBody
    public ResponseEntity<?> slots(@RequestParam("date") String raw) {
        try {
            LocalDate date = LocalDate.parse(raw);
            if (!validDate(date)) return ResponseEntity.badRequest().body(Map.of("message", "Pilih hari ini atau tanggal setelahnya."));
            return ResponseEntity.ok(Map.of("date", date.toString(), "slots", bookingProcess.getAvailableSlots(date)));
        } catch (java.time.format.DateTimeParseException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", "Tanggal tidak valid."));
        } catch (RestClientException ex) {
            return ResponseEntity.status(502).body(Map.of("message", "Jadwal belum dapat dimuat. Coba lagi."));
        }
    }

    private String remember(BookingReceipt receipt, String token, HttpSession session) {
        if (receipt.id() == null || receipt.id() < 1) throw new RestClientException("ID hasil booking tidak valid.");
        Map<Long, String> owned = new HashMap<>();
        if (session.getAttribute(OWNED) instanceof Map<?, ?> previous)
            previous.forEach((k, v) -> { if (k instanceof Long a && v instanceof String b) owned.put(a, b); });
        owned.put(receipt.id(), token);
        session.setAttribute(OWNED, owned);
        session.setAttribute(RECEIPT, receipt);
        session.setAttribute(COMPLETED_TOKEN, token);
        session.removeAttribute(TOKEN);
        session.removeAttribute(PENDING);
        return "redirect:/booking/grooming/" + receipt.id();
    }
    private String ownerToken(HttpSession session, Long id) {
        if (session.getAttribute(OWNED) instanceof Map<?, ?> owned && owned.get(id) instanceof String token) return token;
        return null;
    }
    private GuestBookingForm copy(GuestBookingForm form) {
        GuestBookingForm copy = new GuestBookingForm();
        copy.setCustomerName(form.getCustomerName()); copy.setCustomerPhone(form.getCustomerPhone());
        copy.setCustomerEmail(form.getCustomerEmail()); copy.setServiceId(form.getServiceId());
        copy.setPetName(form.getPetName()); copy.setPetType(form.getPetType());
        copy.setBookingDate(form.getBookingDate()); copy.setSlotCode(form.getSlotCode()); copy.setNotes(form.getNotes());
        return copy;
    }

    private Choices prepare(GuestBookingForm form, Model model,
            HttpSession session, HttpServletResponse response) {
        initialize(form, model, session);
        try {
            List<GroomingServiceResponse> services = serviceProcess.getAllServices()
                    .stream().filter(service -> Boolean.TRUE.equals(service.getActive())
                            && service.getPrice().signum() > 0
                            && Set.of("CAT", "DOG", "BOTH").contains(service.getPetType()))
                    .toList();
            model.addAttribute("services", services);
            List<AvailableSlot> slots = List.of();
            LocalDate date = form.getBookingDate();
            if (validDate(date)) {
                slots = bookingProcess.getAvailableSlots(date);
                model.addAttribute("slotsDate", date);
            }
            model.addAttribute("slots", slots);
            model.addAttribute("bookingDisabled", session.getAttribute(PENDING) != null || services.isEmpty()
                    || slots.stream().noneMatch(AvailableSlot::available));
            return new Choices(services, slots, true);
        } catch (RestClientException ex) {
            response.setStatus(502);
            model.addAttribute("errorMessage",
                    "Layanan atau jadwal belum dapat dimuat. Silakan periksa lagi.");
            return new Choices(List.of(), List.of(), false);
        }
    }

    private void initialize(GuestBookingForm form, Model model, HttpSession session) {
        model.addAttribute("bookingForm", form);
        model.addAttribute("receipt", null);
        model.addAttribute("services", List.of());
        model.addAttribute("slots", List.of());
        model.addAttribute("slotsDate", null);
        model.addAttribute("minDate", LocalDate.now(ZONE).toString());
        model.addAttribute("bookingDisabled", true);
        model.addAttribute("saveUncertain", session.getAttribute(PENDING) != null);
        model.addAttribute("errorMessage", null);
        synchronized (session) {
            if (session.getAttribute(TOKEN) == null) {
                byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
                session.setAttribute(TOKEN, HexFormat.of().formatHex(bytes));
            }
            model.addAttribute("bookingToken", session.getAttribute(TOKEN));
        }
    }

    private boolean validToken(HttpSession session, String token) {
        return !token.isBlank() && token.equals(session.getAttribute(TOKEN));
    }

    private String expiredForm(GuestBookingForm form, Model model,
            HttpSession session, HttpServletResponse response) {
        initialize(form, model, session);
        response.setStatus(403);
        model.addAttribute("errorMessage",
                "Formulir sudah tidak berlaku. Muat ulang formulir sebelum melanjutkan.");
        return VIEW;
    }

    private boolean validDate(LocalDate date) {
        return date != null && date.getYear() <= 9999
                && !date.isBefore(LocalDate.now(ZONE));
    }

    private void validateDate(GuestBookingForm form, BindingResult errors) {
        if (!errors.hasFieldErrors("bookingDate") && !validDate(form.getBookingDate())) {
            errors.rejectValue("bookingDate", "invalidDate",
                    "Pilih tanggal hari ini atau setelahnya dengan tahun maksimal 9999.");
        }
    }

    private String backendMessage(RestClientResponseException ex) {
        try {
            ApiResponse<Object> body = ex.getResponseBodyAs(
                    new ParameterizedTypeReference<ApiResponse<Object>>() { });
            if (body != null && body.status() != null
                    && body.status().responseMessage() != null
                    && !body.status().responseMessage().isBlank()
                    && body.status().responseMessage().length() <= 500) {
                return body.status().responseMessage();
            }
        } catch (RestClientException exRead) {
            // Gunakan pesan umum jika respons penolakan tidak sesuai.
        }
        return "Booking belum dapat dibuat. Periksa data dan pilih slot yang tersedia.";
    }

    private record Choices(List<GroomingServiceResponse> services,
            List<AvailableSlot> slots, boolean loaded) { }
}