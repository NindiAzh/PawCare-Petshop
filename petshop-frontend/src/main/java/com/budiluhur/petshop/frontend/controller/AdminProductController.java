package com.budiluhur.petshop.frontend.controller;

import java.io.IOException;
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
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.ProductForm;
import com.budiluhur.petshop.frontend.model.ProductResponse;
import com.budiluhur.petshop.frontend.process.ProductProcess;
import com.budiluhur.petshop.frontend.storage.ProductImageStorage;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private static final Logger log =
            LoggerFactory.getLogger(AdminProductController.class);

    private static final String LIST_VIEW = "admin/products/list";
    private static final String FORM_VIEW = "admin/products/form";
    private static final String DELETE_VIEW = "admin/products/delete";

    private final ProductProcess productProcess;
    private final ProductImageStorage imageStorage;

    public AdminProductController(ProductProcess productProcess,
            ProductImageStorage imageStorage) {
        this.productProcess = productProcess;
        this.imageStorage = imageStorage;
    }

    @InitBinder("productForm")
    public void initProductFormBinder(WebDataBinder binder) {
        binder.setAllowedFields(
                "sku", "name", "category", "petType", "price",
                "stock", "description", "imageFile", "active"
        );
        binder.registerCustomEditor(
                String.class, new StringTrimmerEditor(true));
    }

    @GetMapping
    public String showProducts(
            @RequestParam(name = "q", defaultValue = "") String q,
            Model model,
            HttpServletResponse response) {

        String query = q.trim();
        String keyword = query.toLowerCase(Locale.ROOT);

        model.addAttribute("query", query);
        model.addAttribute("products", List.of());
        model.addAttribute("totalProducts", 0);
        model.addAttribute("errorMessage", null);

        try {
            List<ProductResponse> allProducts =
                    productProcess.getAllProducts();

            List<ProductResponse> products = allProducts.stream()
                    .filter(product ->
                            keyword.isEmpty()
                            || product.getName()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(keyword)
                            || product.getSku()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(keyword))
                    .toList();

            model.addAttribute("products", products);
            model.addAttribute("totalProducts", allProducts.size());

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil daftar produk dari API.", ex);
            response.setStatus(HttpStatus.BAD_GATEWAY.value());

            model.addAttribute(
                    "errorMessage",
                    "Daftar produk belum dapat dimuat. "
                    + "Silakan coba lagi."
            );
        }

        return LIST_VIEW;
    }

    @GetMapping("/add")
    public String showAddForm(Model model) {
        prepareForm(model, null);
        model.addAttribute("productForm", new ProductForm());
        model.addAttribute("fieldErrors", Map.of());
        return FORM_VIEW;
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showProductError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID produk harus lebih besar dari nol.");
        }

        try {
            ProductResponse product = productProcess.getProductById(id);

            if (!id.equals(product.getId())) {
                throw new RestClientException(
                        "ID produk pada respons backend tidak sesuai.");
            }

            prepareForm(model, id);
            model.addAttribute("productForm", toProductForm(product));
            model.addAttribute("fieldErrors", Map.of());
            return FORM_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showProductError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data produk tidak dapat dibuka."));
            }

            log.warn("Gagal mengambil produk {} dari API. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal mengambil produk {} dari API.", id, ex);
        }

        return showProductError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data produk belum dapat dimuat. Silakan coba lagi.");
    }

    @GetMapping("/delete/{id}")
    public String showDeleteConfirmation(
            @PathVariable("id") Long id,
            Model model,
            HttpServletResponse response) {

        if (id <= 0) {
            return showProductError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID produk harus lebih besar dari nol.");
        }

        try {
            ProductResponse product = productProcess.getProductById(id);

            if (!id.equals(product.getId())) {
                throw new RestClientException(
                        "ID produk pada respons backend tidak sesuai.");
            }

            model.addAttribute("product", product);
            return DELETE_VIEW;

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404) {
                return showProductError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex, "Data produk tidak dapat dibuka."));
            }

            log.warn("Gagal membuka konfirmasi hapus produk {}. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal membuka konfirmasi hapus produk {}.", id, ex);
        }

        return showProductError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Data produk belum dapat dimuat. Silakan coba lagi.");
    }

    @PostMapping("/add")
    public String saveProduct(
            @Valid @ModelAttribute("productForm") ProductForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        return saveProductForm(
                null, form, bindingResult, model,
                redirectAttributes, response);
    }

    @PostMapping("/edit/{id}")
    public String updateProduct(
            @PathVariable("id") Long id,
            @Valid @ModelAttribute("productForm") ProductForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        if (id <= 0) {
            return showProductError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID produk harus lebih besar dari nol.");
        }

        return saveProductForm(
                id, form, bindingResult, model,
                redirectAttributes, response);
    }

    @PostMapping("/delete/{id}")
    public String deleteProduct(
            @PathVariable("id") Long id,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        model.addAttribute("errorTitle", "Penghapusan produk");

        if (id <= 0) {
            return showProductError(
                    model, response, HttpStatus.BAD_REQUEST,
                    "ID produk harus lebih besar dari nol.");
        }

        try {
            productProcess.deleteProduct(id);

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Produk berhasil dihapus.");

            return "redirect:/admin/products";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();

            if (status == 400 || status == 404 || status == 409) {
                return showProductError(
                        model, response, HttpStatus.valueOf(status),
                        getBackendErrorMessage(
                                ex,
                                "Produk belum dapat dihapus. "
                                + "Periksa data produk, lalu coba lagi."));
            }

            log.warn("Gagal menghapus produk {} melalui API. HTTP {}.",
                    id, status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal memperoleh hasil penghapusan produk {}.", id, ex);
        }

        return showProductError(
                model, response, HttpStatus.BAD_GATEWAY,
                "Hasil penghapusan belum dapat dipastikan. "
                + "Periksa daftar produk sebelum mencoba menghapus lagi.");
    }

    private String saveProductForm(
            Long id,
            ProductForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            HttpServletResponse response) {

        prepareForm(model, id);
        // imagePath is derived by the server; it is never accepted from the form.
        form.setImagePath(null);

        if (id != null) {
            try {
                ProductResponse current = productProcess.getProductById(id);
                if (!id.equals(current.getId())) {
                    throw new RestClientException("ID produk tidak sesuai.");
                }
                form.setImagePath(current.getImagePath());
            } catch (RestClientException ex) {
                log.warn("Gagal membaca gambar produk sebelum edit {}.", id, ex);
                bindingResult.reject("product.readUnavailable",
                        "Data produk belum dapat dibaca. Muat ulang halaman edit sebelum menyimpan.");
                return showFormWithErrors(bindingResult, model, response,
                        HttpStatus.BAD_GATEWAY);
            }
        }

        String previousImagePath = form.getImagePath();
        if (bindingResult.hasErrors()) {
            return showFormWithErrors(
                    bindingResult, model, response, HttpStatus.BAD_REQUEST);
        }

        String newImagePath = null;
        if (hasSelectedImage(form)) {
            try {
                newImagePath = imageStorage.store(form.getImageFile());
                form.setImagePath(newImagePath);
            } catch (IllegalArgumentException ex) {
                bindingResult.rejectValue("imageFile", "product.invalidImage", ex.getMessage());
                return showFormWithErrors(bindingResult, model, response,
                        HttpStatus.BAD_REQUEST);
            } catch (IOException ex) {
                log.error("Gagal menyimpan file gambar produk.", ex);
                bindingResult.rejectValue("imageFile", "product.imageStorageUnavailable",
                        "Gambar belum dapat disimpan. Coba lagi atau periksa folder penyimpanan.");
                return showFormWithErrors(bindingResult, model, response,
                        HttpStatus.SERVICE_UNAVAILABLE);
            }
        }

        try {
            if (id == null) {
                productProcess.addProduct(form);
            } else {
                ProductResponse updated = productProcess.updateProduct(id, form);
                if (!id.equals(updated.getId())) {
                    throw new RestClientException(
                            "ID hasil pembaruan dari backend tidak sesuai.");
                }
            }

            // Retain older images: another product may still refer to the same file.
            redirectAttributes.addFlashAttribute("successMessage",
                    id == null ? "Produk berhasil ditambahkan."
                            : "Produk berhasil diperbarui.");
            return "redirect:/admin/products";

        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 400 || status == 409) {
                // Only discard a new file when the API explicitly rejects the save.
                discardRejectedImage(newImagePath);
                form.setImagePath(previousImagePath);
                bindingResult.reject("product.rejected",
                        getBackendErrorMessage(ex,
                                "Produk belum dapat disimpan. Periksa kembali isian formulir."));
                return showFormWithErrors(bindingResult, model, response,
                        HttpStatus.BAD_REQUEST);
            }
            log.warn("Gagal menyimpan produk ke API. HTTP {}.", status, ex);

        } catch (RestClientException ex) {
            log.warn("Gagal memperoleh hasil penyimpanan produk dari API.", ex);
        }

        // A timeout/5xx/bad response can occur after a successful database commit.
        // Keep the new file so a saved product does not lose its photo.
        form.setImagePath(previousImagePath);
        bindingResult.reject("product.saveUnavailable",
                "Hasil penyimpanan belum dapat dipastikan. "
                + "Periksa daftar produk sebelum mengirim ulang.");
        return showFormWithErrors(bindingResult, model, response,
                HttpStatus.BAD_GATEWAY);
    }

    private boolean hasSelectedImage(ProductForm form) {
        MultipartFile file = form.getImageFile();
        return file != null && (!file.isEmpty()
                || (file.getOriginalFilename() != null
                    && !file.getOriginalFilename().isBlank()));
    }

    private void discardRejectedImage(String path) {
        if (path == null) {
            return;
        }
        try {
            imageStorage.discard(path);
        } catch (IOException ex) {
            log.warn("File gambar dari penyimpanan yang ditolak belum dapat dibersihkan.", ex);
        }
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleOversizedImage(HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("uploadError",
                "Ukuran gambar maksimal 5 MB. Pilih file yang lebih kecil dan isi ulang formulir.");
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "redirect:" + (path.matches("/admin/products/edit/[1-9][0-9]*")
                ? path : "/admin/products/add");
    }

    private void prepareForm(Model model, Long id) {
        model.addAttribute("editMode", id != null);
        model.addAttribute("productId", id);
    }

    private ProductForm toProductForm(ProductResponse product) {
        ProductForm form = new ProductForm();
        form.setSku(product.getSku());
        form.setName(product.getName());
        form.setCategory(product.getCategory());
        form.setPetType(product.getPetType());
        form.setPrice(product.getPrice());
        form.setStock(product.getStock());
        form.setDescription(product.getDescription());
        form.setImagePath(product.getImagePath());
        form.setActive(product.getActive());
        return form;
    }

    private String showProductError(
            Model model,
            HttpServletResponse response,
            HttpStatus status,
            String message) {

        model.addAttribute("query", "");
        model.addAttribute("products", List.of());
        model.addAttribute("totalProducts", 0);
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
                    case "price" ->
                            "Harga harus berupa angka, contoh: 68000.50.";
                    case "stock" ->
                            "Stok harus berupa bilangan bulat.";
                    case "active" ->
                            "Status aktif tidak valid.";
                    default ->
                            "Nilai kolom tidak valid.";
                };
            }

            fieldErrors.putIfAbsent(
                    error.getField(),
                    message == null ? "Nilai kolom tidak valid." : message
            );
        }

        model.addAttribute("fieldErrors", fieldErrors);
        Object form = model.getAttribute("productForm");
        model.addAttribute("imageSelectionLost",
                form instanceof ProductForm productForm && hasSelectedImage(productForm));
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
            log.debug("Pesan penolakan produk dari API tidak dapat dibaca.");
        }

        return fallbackMessage;
    }
}
