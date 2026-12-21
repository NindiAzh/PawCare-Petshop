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
import com.budiluhur.petshop.frontend.model.CustomerForm;
import com.budiluhur.petshop.frontend.model.CustomerResponse;

@Service
public class CustomerProcess {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public CustomerProcess(
            RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl) {

        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.trim().replaceAll("/+$", "");
    }

    public List<CustomerResponse> getAllCustomers() {
        ResponseEntity<ApiResponse<List<CustomerResponse>>> response =
                restTemplate.exchange(
                        baseUrl + "/customer/getAll",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<List<CustomerResponse>>>() {
                        }
                );

        ApiResponse<List<CustomerResponse>> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(
                    "Respons daftar pelanggan dari backend tidak sesuai.");
        }

        for (CustomerResponse customer : body.data()) {
            validateCustomer(customer);
        }

        return List.copyOf(body.data());
    }

    public CustomerResponse getCustomerById(Long id) {
        ResponseEntity<ApiResponse<CustomerResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/customer/getById/{id}",
                        HttpMethod.GET,
                        null,
                        new ParameterizedTypeReference<
                                ApiResponse<CustomerResponse>>() {
                        },
                        id
                );

        return readCustomerResponse(
                response,
                "Respons detail pelanggan dari backend tidak sesuai.");
    }

    public CustomerResponse addCustomer(CustomerForm form) {
        ResponseEntity<ApiResponse<CustomerResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/customer/add",
                        HttpMethod.POST,
                        createRequest(form),
                        new ParameterizedTypeReference<
                                ApiResponse<CustomerResponse>>() {
                        }
                );

        return readCustomerResponse(
                response,
                "Respons penambahan pelanggan dari backend tidak sesuai.");
    }

    public CustomerResponse updateCustomer(Long id, CustomerForm form) {
        ResponseEntity<ApiResponse<CustomerResponse>> response =
                restTemplate.exchange(
                        baseUrl + "/customer/update/{id}",
                        HttpMethod.PUT,
                        createRequest(form),
                        new ParameterizedTypeReference<
                                ApiResponse<CustomerResponse>>() {
                        },
                        id
                );

        return readCustomerResponse(
                response,
                "Respons pembaruan pelanggan dari backend tidak sesuai.");
    }

    public void deleteCustomer(Long id) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        HttpEntity<Void> request = new HttpEntity<>(headers);

        ResponseEntity<ApiResponse<Object>> response =
                restTemplate.exchange(
                        baseUrl + "/customer/deleteById/{id}",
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
                    "Respons penghapusan pelanggan dari backend tidak sesuai.");
        }
    }

    private HttpEntity<CustomerForm> createRequest(CustomerForm form) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return new HttpEntity<>(form, headers);
    }

    private CustomerResponse readCustomerResponse(
            ResponseEntity<ApiResponse<CustomerResponse>> response,
            String errorMessage) {

        ApiResponse<CustomerResponse> body = response.getBody();

        if (response.getStatusCode().value() != 200
                || body == null
                || body.status() == null
                || !Integer.valueOf(200).equals(
                        body.status().responseCode())
                || body.data() == null) {

            throw new RestClientException(errorMessage);
        }

        validateCustomer(body.data());
        return body.data();
    }

    private void validateCustomer(CustomerResponse customer) {
        if (customer == null
                || customer.getId() == null
                || customer.getId() <= 0
                || customer.getName() == null
                || customer.getName().isBlank()
                || customer.getPhone() == null
                || customer.getPhone().isBlank()
                || customer.getActive() == null) {

            throw new RestClientException(
                    "Data pelanggan dari backend tidak lengkap.");
        }
    }
}