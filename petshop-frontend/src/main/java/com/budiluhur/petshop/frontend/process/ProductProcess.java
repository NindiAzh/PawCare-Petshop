package com.budiluhur.petshop.frontend.process;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.budiluhur.petshop.frontend.model.ApiResponse;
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

        return List.copyOf(body.data());
    }
}