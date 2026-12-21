package com.budiluhur.petshop.frontend.config;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.budiluhur.petshop.frontend.controller.AdminAccessController;
import com.budiluhur.petshop.frontend.storage.ProductImageStorage;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

@ControllerAdvice(assignableTypes = AdminAccessController.class)
public class ProductUploadErrorAdvice {

    @ModelAttribute
    public void detectRejectedLargeUpload(HttpServletRequest request) {
        // Tomcat can reject an oversized multipart body before CSRF reads its token.
        // Translate only that recorded failure on the access-denied forward.
        if (request.getDispatcherType() == DispatcherType.FORWARD
                && Boolean.TRUE.equals(request.getAttribute(
                        "org.apache.catalina.parameter_parse_failed"))
                && "POST_TOO_LARGE".equals(String.valueOf(request.getAttribute(
                        "org.apache.catalina.parameter_parse_failed_reason")))
                && originalProductForm(request) != null) {
            throw new MaxUploadSizeExceededException(ProductImageStorage.MAX_BYTES);
        }
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String showUploadLimit(HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("uploadError",
                "Ukuran gambar maksimal 5 MB. Pilih file yang lebih kecil dan isi ulang formulir.");
        String form = originalProductForm(request);
        return "redirect:" + (form == null ? "/admin/products/add" : form);
    }

    private String originalProductForm(HttpServletRequest request) {
        Object original = request.getAttribute(RequestDispatcher.FORWARD_REQUEST_URI);
        if (!(original instanceof String uri)) {
            return null;
        }
        String context = request.getContextPath();
        if (!uri.startsWith(context)) {
            return null;
        }
        String path = uri.substring(context.length());
        return path.matches("/admin/products/(add|edit/[1-9][0-9]*)") ? path : null;
    }
}
