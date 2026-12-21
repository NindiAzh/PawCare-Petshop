package com.budiluhur.petshop.frontend.process;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.budiluhur.petshop.frontend.model.ApiResponse;
import com.budiluhur.petshop.frontend.model.ProductForm;
import com.budiluhur.petshop.frontend.model.ProductResponse;

@Service
public class ProductProcess {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public ProductProcess(
            RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl) {

        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
    }

    public List<ProductResponse> getAllProducts() {
        ResponseEntity<ApiResponse<List<ProductResponse>>> response =
                restTemplate.exchange(
                        baseUrl + "/product/getAll",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<List<ProductResponse>>>() {
                        }
                );

        ApiResponse<List<ProductResponse>> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons daftar produk dari backend tidak sesuai.");
        }

        for (ProductResponse product : body.data()) {
            validateProduct(product);
        }

        return List.copyOf(body.data());
    }

    public ProductResponse getProductById(Long id) {
        ResponseEntity<ApiResponse<ProductResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/product/getById/{id}",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<ProductResponse>>() {
                        },
                        id
                );

        ApiResponse<ProductResponse> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons detail produk dari backend tidak sesuai.");
        }

        validateProduct(body.data());
        return body.data();
    }

    public ProductResponse addProduct(ProductForm form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        HttpEntity<ProductForm> request = new HttpEntity<>(form, headers);

        ResponseEntity<ApiResponse<ProductResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/product/add",
                        HttpMethod.POST,
                        request,
                        new ParameterizedTypeReference<
                                ApiResponse<ProductResponse>>() {
                        }
                );

        ApiResponse<ProductResponse> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons penambahan produk dari backend tidak sesuai.");
        }

        validateProduct(body.data());
        return body.data();
    }

    public ProductResponse updateProduct(Long id, ProductForm form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        HttpEntity<ProductForm> request = new HttpEntity<>(form, headers);

        ResponseEntity<ApiResponse<ProductResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/product/update/{id}",
                        HttpMethod.PUT,
                        request,
                        new ParameterizedTypeReference<
                                ApiResponse<ProductResponse>>() {
                        },
                        id
                );

        ApiResponse<ProductResponse> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons pembaruan produk dari backend tidak sesuai.");
        }

        validateProduct(body.data());
        return body.data();
    }

    public void deleteProduct(Long id) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        HttpEntity<Void> request = new HttpEntity<>(headers);

        ResponseEntity<ApiResponse<Object>> response =
                restTemplate.exchange(
                        baseUrl + "/product/deleteById/{id}",
                        HttpMethod.DELETE,
                        request,
                        new ParameterizedTypeReference<ApiResponse<Object>>() {
                        },
                        id
                );

        ApiResponse<Object> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())) {

            throw new RestClientException(
                    "Respons penghapusan produk dari backend tidak sesuai.");
        }
    }

    private void validateProduct(ProductResponse product) {
        if (product == null
                || product.getId() == null
                || product.getSku() == null
                || product.getSku().isBlank()
                || product.getName() == null
                || product.getName().isBlank()
                || product.getCategory() == null
                || product.getPetType() == null
                || product.getPrice() == null
                || product.getStock() == null
                || product.getActive() == null) {

            throw new RestClientException(
                    "Data produk dari backend tidak lengkap.");
        }
    }
}