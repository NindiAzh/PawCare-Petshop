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
import com.budiluhur.petshop.frontend.model.CustomerForm;
import com.budiluhur.petshop.frontend.model.CustomerResponse;
import com.budiluhur.petshop.frontend.process.CustomerProcess;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/customers")
public class AdminCustomerController {

    private static final Logger log =
            LoggerFactory.getLogger(AdminCustomerController.class);

    private static final String LIST_VIEW = "admin/customers/list";
    private static final String FORM_VIEW = "admin/customers/form";
    private static final String DELETE_VIEW = "admin/customers/delete";

    private final CustomerProcess customerProcess;

    public AdminCustomerController(CustomerProcess customerProcess) {
        this.customerProcess = customerProcess;
    }

    @InitBinder("customerForm")
    public void initCustomerFormBinder(WebDataBinder binder) {
        binder.setAllowedFields("name", "phone", "email", "active");
        binder.registerCustomEditor(
                String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String showCustomers(
            @RequestParam(name = "q", defaultValue = "") String q,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String keyword = query.toLowerCase(Locale.ROOT);
        String phoneKeyword = normalizePhoneSearch(query);

        model.addAttribute("query", query);
        model.addAttribute("customers", List.of());
        model.addAttribute("totalCustomers", 0);
        model.addAttribute("errorMessage", null);
        model.addAttribute("errorTitle", null);

        try {
            List<CustomerResponse> allCustomers =
                    customerProcess.getAllCustomers();

            List<CustomerResponse> customers = allCustomers.stream()
                    .filter(customer -> matchesSearch(
                            customer, keyword, phoneKeyword))
                    .toList();

            model.addAttribute("customers", customers);
            model.addAttribute("totalCustomers", allCustomers.size());

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil daftar pelanggan dari API.", ex);
            response.setStatus(HttpStatus.BAD_GATEWAY.value());

            model.addAttribute(
                    "errorMessage",
                    "Daftar pelanggan belum dapat dimuat. "
                    + "Silakan coba lagi."
            );
        }

        return LIST_VIEW;
    }

    @GetMapping("/add")
    public String showAddForm(Model model) {
        prepareForm(model, null);
        model.addAttribute("customerForm", new CustomerForm());
        model.addAttribute("fieldErrors", Map.of());
        return FORM_VIEW;
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showCustomerError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID pelanggan harus lebih besar dari nol.");
        }

        try {
            CustomerResponse customer =
                    customerProcess.getCustomerById(id);

            if (!id.equals(customer.getId())) {
                throw new RestClientException(
                        "ID pelanggan pada respons backend tidak sesuai.");
            }

            prepareForm(model, id);
            model.addAttribute("customerForm", toCustomerForm(customer));
            model.addAttribute("fieldErrors", Map.of());
            return FORM_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showCustomerError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data pelanggan tidak dapat dibuka."));
            }

            log.warn("Gagal mengambil pelanggan {}. HTTP {}.", id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil pelanggan {} dari API.", id, ex);
        }

        return showCustomerError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data pelanggan belum dapat dimuat. Silakan coba lagi.");
    }

    @GetMapping("/delete/{id}")
    public String showDeleteConfirmation(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showCustomerError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID pelanggan harus lebih besar dari nol.");
        }

        try {
            CustomerResponse customer =
                    customerProcess.getCustomerById(id);

            if (!id.equals(customer.getId())) {
                throw new RestClientException(
                        "ID pelanggan pada respons backend tidak sesuai.");
            }

            model.addAttribute("customer", customer);
            return DELETE_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showCustomerError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data pelanggan tidak dapat dibuka."));
            }

            log.warn("Gagal membuka konfirmasi hapus pelanggan {}. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal membuka konfirmasi hapus pelanggan {}.", id, ex);
        }

        return showCustomerError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data pelanggan belum dapat dimuat. Silakan coba lagi.");
    }

    @PostMapping("/add")
    public String saveCustomer(
            @Valid @ModelAttribute("customerForm") CustomerForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        return saveCustomerForm(
                null, form, bindingResult, model,
                redirectAttributes, response);
    }

    @PostMapping("/edit/{id}")
    public String updateCustomer(
            @PathVariable("id") Long id,
            @Valid @ModelAttribute("customerForm") CustomerForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        if (id <= 0) {
            return showCustomerError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID pelanggan harus lebih besar dari nol.");
        }

        return saveCustomerForm(
                id, form, bindingResult, model,
                redirectAttributes, response);
    }

    @PostMapping("/delete/{id}")
    public String deleteCustomer(
            @PathVariable("id") Long id,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        String errorTitle = "Penghapusan pelanggan";

        if (id <= 0) {
            return showCustomerError(
                    model, response, HttpStatus.BAD_REQUEST,
                    errorTitle,
                    "ID pelanggan harus lebih besar dari nol.");
        }

        try {
            customerProcess.deleteCustomer(id);

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Pelanggan berhasil dihapus.");

            return "redirect:/admin/customers";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404 || status == 409) {
                return showCustomerError(
                        model, response, HttpStatus.valueOf(status),
                        errorTitle,
                        getBackendErrorMessage(
                                ex,
                                "Pelanggan belum dapat dihapus. "
                                + "Periksa data pelanggan, lalu coba lagi."));
            }

            log.warn("Gagal menghapus pelanggan {} melalui API. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal memperoleh hasil penghapusan pelanggan {}.", id, ex);
        }

        return showCustomerError(
                model, response, HttpStatus.BAD_GATEWAY,
                errorTitle,
                "Hasil penghapusan belum dapat dipastikan. "
                + "Periksa daftar pelanggan sebelum mencoba menghapus lagi.");
    }

    private String saveCustomerForm(
            Long id,
            CustomerForm form,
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
                customerProcess.addCustomer(form);
            } else {
                CustomerResponse updated =
                        customerProcess.updateCustomer(id, form);

                if (!id.equals(updated.getId())) {
                    throw new RestClientException(
                            "ID hasil pembaruan dari backend tidak sesuai.");
                }
            }

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    id == null
                            ? "Pelanggan berhasil ditambahkan."
                            : "Pelanggan berhasil diperbarui."
            );

            return "redirect:/admin/customers";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (id != null && status == 404) {
                return showCustomerError(
                        model, response, HttpStatus.NOT_FOUND,
                        getBackendErrorMessage(
                                ex, "Pelanggan yang akan diperbarui tidak ditemukan."));
            }

            if (status == 400 || status == 409) {
                bindingResult.reject(
                        "customer.rejected",
                        getBackendErrorMessage(
                                ex,
                                "Pelanggan belum dapat disimpan. "
                                + "Periksa kembali isian formulir.")
                );

                return showFormWithErrors(
                        bindingResult, model, response,
                        HttpStatus.BAD_REQUEST);
            }

            log.warn("Gagal menyimpan pelanggan ke API. HTTP {}.", status, ex);

        } catch (RestClientException ex) {
            log.warn(
                    "Gagal memperoleh hasil penyimpanan pelanggan dari API.",
                    ex);
        }

        bindingResult.reject(
                "customer.saveUnavailable",
                "Hasil penyimpanan belum dapat dipastikan. "
                + "Periksa daftar pelanggan sebelum mengirim ulang."
        );

        return showFormWithErrors(
                bindingResult, model, response, HttpStatus.BAD_GATEWAY);
    }

    private void prepareForm(Model model, Long id) {
        model.addAttribute("editMode", id != null);
        model.addAttribute("customerId", id);
    }

    private CustomerForm toCustomerForm(CustomerResponse customer) {
        CustomerForm form = new CustomerForm();
        form.setName(customer.getName());
        form.setPhone(customer.getPhone());
        form.setEmail(customer.getEmail());
        form.setActive(customer.getActive());
        return form;
    }

    private String showCustomerError(
            Model model,
            HttpServletResponse response,
            HttpStatus status,
            String message) {

        return showCustomerError(
                model, response, status,
                "Data pelanggan tidak dapat dibuka", message);
    }

    private String showCustomerError(
            Model model,
            HttpServletResponse response,
            HttpStatus status,
            String title,
            String message) {

        model.addAttribute("query", "");
        model.addAttribute("customers", List.of());
        model.addAttribute("totalCustomers", 0);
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
                message = "active".equals(error.getField())
                        ? "Status aktif tidak valid."
                        : "Nilai kolom tidak valid.";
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
            log.debug("Pesan penolakan pelanggan dari API tidak dapat dibaca.");
        }

        return fallbackMessage;
    }

    private boolean matchesSearch(
            CustomerResponse customer,
            String keyword,
            String phoneKeyword) {

        String email = customer.getEmail() == null
                ? "" : customer.getEmail();

        return keyword.isEmpty()
                || customer.getName()
                        .toLowerCase(Locale.ROOT).contains(keyword)
                || customer.getPhone()
                        .toLowerCase(Locale.ROOT).contains(keyword)
                || email.toLowerCase(Locale.ROOT).contains(keyword)
                || (!phoneKeyword.isEmpty()
                        && normalizePhoneSearch(customer.getPhone())
                                .contains(phoneKeyword));
    }

    private String normalizePhoneSearch(String value) {
        if (value == null || !value.matches("[+()0-9\\s.-]+")) {
            return "";
        }

        String digits = value.replaceAll("[^0-9]", "");

        if (digits.startsWith("0")) {
            return "62" + digits.substring(1);
        }

        return digits;
    }
}