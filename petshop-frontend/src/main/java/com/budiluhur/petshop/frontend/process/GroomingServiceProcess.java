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
import com.budiluhur.petshop.frontend.model.GroomingServiceForm;
import com.budiluhur.petshop.frontend.model.GroomingServiceResponse;

@Service
public class GroomingServiceProcess {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public GroomingServiceProcess(
            RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl) {

        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
    }

    public List<GroomingServiceResponse> getAllServices() {
        ResponseEntity<ApiResponse<List<GroomingServiceResponse>>> response =
                restTemplate.exchange(
                        baseUrl + "/grooming-service/getAll",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<List<GroomingServiceResponse>>>() {
                        }
                );

        ApiResponse<List<GroomingServiceResponse>> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons daftar layanan grooming dari backend tidak sesuai.");
        }

        for (GroomingServiceResponse service : body.data()) {
            validateService(service);
        }

        return List.copyOf(body.data());
    }

    public GroomingServiceResponse getServiceById(Long id) {
        ResponseEntity<ApiResponse<GroomingServiceResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/grooming-service/getById/" + id,
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<GroomingServiceResponse>>() {
                        }
                );

        return readServiceResponse(
                response, "Respons detail layanan grooming dari backend tidak sesuai.");
    }

    public GroomingServiceResponse addService(GroomingServiceForm form) {
        ResponseEntity<ApiResponse<GroomingServiceResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/grooming-service/add",
                        HttpMethod.POST,
                        createJsonRequest(form),
                        new ParameterizedTypeReference<
                                ApiResponse<GroomingServiceResponse>>() {
                        }
                );

        return readServiceResponse(
                response, "Respons penambahan layanan grooming dari backend tidak sesuai.");
    }

    public GroomingServiceResponse updateService(Long id, GroomingServiceForm form) {
        ResponseEntity<ApiResponse<GroomingServiceResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/grooming-service/update/" + id,
                        HttpMethod.PUT,
                        createJsonRequest(form),
                        new ParameterizedTypeReference<
                                ApiResponse<GroomingServiceResponse>>() {
                        }
                );

        return readServiceResponse(
                response, "Respons pembaruan layanan grooming dari backend tidak sesuai.");
    }

    public void deleteService(Long id) {
        ResponseEntity<ApiResponse<Object>> response = restTemplate.exchange(
                baseUrl + "/grooming-service/deleteById/" + id,
                HttpMethod.DELETE,
                null,
                new ParameterizedTypeReference<ApiResponse<Object>>() {
                }
        );

        ApiResponse<Object> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() != null) {

            throw new RestClientException(
                    "Respons penghapusan layanan grooming dari backend tidak sesuai.");
        }
    }

    private HttpEntity<GroomingServiceForm> createJsonRequest(GroomingServiceForm form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return new HttpEntity<>(form, headers);
    }

    private GroomingServiceResponse readServiceResponse(
            ResponseEntity<ApiResponse<GroomingServiceResponse>> response,
            String errorMessage) {

        ApiResponse<GroomingServiceResponse> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(errorMessage);
        }

        validateService(body.data());
        return body.data();
    }

    private void validateService(GroomingServiceResponse service) {
        if (service == null
                || service.getId() == null
                || service.getId() <= 0
                || service.getServiceCode() == null
                || service.getServiceCode().isBlank()
                || service.getName() == null
                || service.getName().isBlank()
                || service.getPetType() == null
                || service.getPetType().isBlank()
                || service.getPrice() == null
                || service.getPrice().signum() < 0
                || service.getActive() == null) {

            throw new RestClientException(
                    "Data layanan grooming dari backend tidak lengkap atau tidak valid.");
        }
    }
}