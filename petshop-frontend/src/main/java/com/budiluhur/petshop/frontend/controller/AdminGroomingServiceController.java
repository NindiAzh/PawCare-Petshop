package com.budiluhur.petshop.frontend.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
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
import com.budiluhur.petshop.frontend.model.GroomingServiceForm;
import com.budiluhur.petshop.frontend.model.GroomingServiceResponse;
import com.budiluhur.petshop.frontend.process.GroomingServiceProcess;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/grooming-services")
public class AdminGroomingServiceController {

    private static final Logger log =
            LoggerFactory.getLogger(AdminGroomingServiceController.class);

    private static final String LIST_VIEW = "admin/grooming-services/list";
    private static final String FORM_VIEW = "admin/grooming-services/form";
    private static final String DELETE_VIEW = "admin/grooming-services/delete";

    private final GroomingServiceProcess groomingServiceProcess;

    public AdminGroomingServiceController(
            GroomingServiceProcess groomingServiceProcess) {
        this.groomingServiceProcess = groomingServiceProcess;
    }

    @InitBinder("groomingServiceForm")
    public void initGroomingServiceFormBinder(WebDataBinder binder) {
        binder.setAllowedFields(
                "serviceCode", "name", "petType", "price", "description", "active");
        binder.registerCustomEditor(
                String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String showServices(
            @RequestParam(name = "q", defaultValue = "") String q,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String keyword = query.toLowerCase(Locale.ROOT);

        model.addAttribute("query", query);
        model.addAttribute("services", List.of());
        model.addAttribute("totalServices", 0);
        model.addAttribute("errorMessage", null);
        model.addAttribute("errorTitle", null);

        try {
            List<GroomingServiceResponse> allServices =
                    groomingServiceProcess.getAllServices();

            List<GroomingServiceResponse> services = allServices.stream()
                    .filter(service -> keyword.isEmpty()
                            || service.getName()
                                    .toLowerCase(Locale.ROOT).contains(keyword)
                            || service.getServiceCode()
                                    .toLowerCase(Locale.ROOT).contains(keyword))
                    .toList();

            model.addAttribute("services", services);
            model.addAttribute("totalServices", allServices.size());

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil daftar layanan grooming dari API.", ex);
            response.setStatus(HttpStatus.BAD_GATEWAY.value());

            model.addAttribute(
                    "errorMessage",
                    "Daftar layanan grooming belum dapat dimuat. "
                    + "Silakan coba lagi."
            );
        }

        return LIST_VIEW;
    }

    @GetMapping("/add")
    public String showAddForm(Model model) {
        prepareForm(model, null);
        model.addAttribute("groomingServiceForm", new GroomingServiceForm());
        model.addAttribute("fieldErrors", Map.of());
        return FORM_VIEW;
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showServiceError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "Layanan yang dipilih tidak valid. Pilih kembali dari daftar.");
        }

        try {
            GroomingServiceResponse service =
                    groomingServiceProcess.getServiceById(id);

            if (!id.equals(service.getId())) {
                throw new RestClientException(
                        "ID layanan pada respons backend tidak sesuai.");
            }

            prepareForm(model, id);
            model.addAttribute("groomingServiceForm", toServiceForm(service));
            model.addAttribute("fieldErrors", Map.of());
            return FORM_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showServiceError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data layanan grooming tidak dapat dibuka."));
            }

            log.warn("Gagal mengambil layanan grooming {}. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil layanan grooming {} dari API.", id, ex);
        }

        return showServiceError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data layanan grooming belum dapat dimuat. Silakan coba lagi.");
    }

    @PostMapping("/add")
    public String saveService(
            @Valid @ModelAttribute("groomingServiceForm") GroomingServiceForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        return saveServiceForm(
                null, form, bindingResult, model, redirectAttributes, response);
    }

    @PostMapping("/edit/{id}")
    public String updateService(
            @PathVariable("id") Long id,
            @Valid @ModelAttribute("groomingServiceForm") GroomingServiceForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        if (id <= 0) {
            return showServiceError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "Layanan yang dipilih tidak valid. Pilih kembali dari daftar.");
        }

        return saveServiceForm(
                id, form, bindingResult, model, redirectAttributes, response);
    }

    @GetMapping("/delete/{id}")
    public String showDeleteConfirmation(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showServiceError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "Layanan yang dipilih tidak valid. Pilih kembali dari daftar.");
        }

        try {
            GroomingServiceResponse service =
                    groomingServiceProcess.getServiceById(id);

            if (!id.equals(service.getId())) {
                throw new RestClientException(
                        "ID layanan pada respons backend tidak sesuai.");
            }

            model.addAttribute("service", service);
            return DELETE_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showServiceError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data layanan grooming tidak dapat dibuka."));
            }

            log.warn("Gagal membuka konfirmasi hapus layanan grooming {}. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal membuka konfirmasi hapus layanan grooming {}.", id, ex);
        }

        return showServiceError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data layanan grooming belum dapat dimuat. Silakan coba lagi.");
    }

    @PostMapping("/delete/{id}")
    public String deleteService(
            @PathVariable("id") Long id,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        if (id <= 0) {
            return showServiceError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "Layanan yang dipilih tidak valid. Pilih kembali dari daftar.");
        }

        try {
            groomingServiceProcess.deleteService(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Layanan grooming berhasil dihapus.");
            return "redirect:/admin/grooming-services";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404 || status == 409) {
                return showServiceError(
                        model, response, HttpStatus.valueOf(status),
                        "Layanan grooming belum dapat dihapus",
                        getBackendErrorMessage(
                                ex, "Layanan grooming belum dapat dihapus."));
            }

            log.warn("Gagal menghapus layanan grooming {}. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal memperoleh hasil penghapusan layanan grooming {}.",
                    id, ex);
        }

        return showServiceError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Hasil penghapusan belum dapat dipastikan",
                "Hasil penghapusan belum dapat dipastikan. "
                + "Periksa daftar layanan sebelum mencoba menghapus lagi.");
    }

    private String saveServiceForm(
            Long id,
            GroomingServiceForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        prepareForm(model, id);

        if (bindingResult.hasErrors()) {
            return showFormWithErrors(
                    bindingResult, model, response, HttpStatus.BAD_REQUEST);
        }

        try {
            if (id == null) {
                groomingServiceProcess.addService(form);
            } else {
                GroomingServiceResponse updated =
                        groomingServiceProcess.updateService(id, form);

                if (!id.equals(updated.getId())) {
                    throw new RestClientException(
                            "ID hasil pembaruan dari backend tidak sesuai.");
                }
            }

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    id == null
                            ? "Layanan grooming berhasil ditambahkan."
                            : "Layanan grooming berhasil diperbarui."
            );
            return "redirect:/admin/grooming-services";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (id != null && status == 404) {
                return showServiceError(
                        model, response, HttpStatus.NOT_FOUND,
                        getBackendErrorMessage(
                                ex, "Layanan yang akan diperbarui tidak ditemukan."));
            }

            if (status == 400 || status == 409) {
                bindingResult.reject(
                        "groomingService.rejected",
                        getBackendErrorMessage(
                                ex,
                                "Layanan grooming belum dapat disimpan. "
                                + "Periksa kembali isian formulir.")
                );

                return showFormWithErrors(
                        bindingResult, model, response, HttpStatus.BAD_REQUEST);
            }

            log.warn("Gagal menyimpan layanan grooming ke API. HTTP {}.",
                    status, ex);

        } catch (RestClientException ex) {
            log.warn(
                    "Gagal memperoleh hasil penyimpanan layanan grooming dari API.",
                    ex);
        }

        bindingResult.reject(
                "groomingService.saveUnavailable",
                "Hasil penyimpanan belum dapat dipastikan. "
                + "Periksa daftar layanan sebelum mengirim ulang."
        );

        return showFormWithErrors(
                bindingResult, model, response, HttpStatus.BAD_GATEWAY);
    }

    private void prepareForm(Model model, Long id) {
        model.addAttribute("editMode", id != null);
        model.addAttribute("groomingServiceId", id);
    }

    private GroomingServiceForm toServiceForm(GroomingServiceResponse service) {
        GroomingServiceForm form = new GroomingServiceForm();
        form.setServiceCode(service.getServiceCode());
        form.setName(service.getName());
        form.setPetType(service.getPetType());
        form.setPrice(service.getPrice());
        form.setDescription(service.getDescription());
        form.setActive(service.getActive());
        return form;
    }

    private String showServiceError(
            Model model,
            HttpServletResponse response,
            HttpStatus status,
            String message) {

        return showServiceError(
                model, response, status,
                "Layanan grooming tidak tersedia", message);
    }

    private String showServiceError(
            Model model,
            HttpServletResponse response,
            HttpStatus status,
            String title,
            String message) {

        model.addAttribute("query", "");
        model.addAttribute("services", List.of());
        model.addAttribute("totalServices", 0);
        model.addAttribute("errorTitle", title);
        model.addAttribute("errorMessage", message);
        response.setStatus(status.value());
        return LIST_VIEW;
    }

    private String showFormWithErrors(
            BindingResult bindingResult,
            Model model,
            HttpServletResponse response,
            HttpStatus status) {

        Map<String, String> fieldErrors = new LinkedHashMap<>();

        for (FieldError error : bindingResult.getFieldErrors()) {
            String message = error.getDefaultMessage();

            if (error.isBindingFailure()) {
                message = switch (error.getField()) {
                    case "price" -> "Harga harus berupa angka, contoh: 95000.50.";
                    case "active" -> "Status aktif tidak valid.";
                    default -> "Nilai kolom tidak valid.";
                };
            }

            fieldErrors.putIfAbsent(
                    error.getField(),
                    message == null ? "Nilai kolom tidak valid." : message
            );
        }

        model.addAttribute("fieldErrors", fieldErrors);
        response.setStatus(status.value());
        return FORM_VIEW;
    }

    private String getBackendErrorMessage(
            RestClientResponseException ex,
            String fallbackMessage) {

        try {
            ApiResponse<Object> body = ex.getResponseBodyAs(
                    new ParameterizedTypeReference<ApiResponse<Object>>() {
                    }
            );

            if (body != null
                    && body.status() != null
                    && Integer.valueOf(ex.getStatusCode().value())
                            .equals(body.status().responseCode())) {

                String message = body.status().responseMessage();

                if (message != null && !message.isBlank()) {
                    return message.trim();
                }
            }

        } catch (RestClientException | IllegalStateException decodeError) {
            log.debug("Pesan penolakan layanan grooming dari API tidak dapat dibaca.");
        }

        return fallbackMessage;
    }
}