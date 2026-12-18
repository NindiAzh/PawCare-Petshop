package com.budiluhur.petshop.backend.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.CustomerRequest;
import com.budiluhur.petshop.backend.dto.CustomerResponse;
import com.budiluhur.petshop.backend.entity.Customer;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.repository.CustomerRepository;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public List<CustomerResponse> getAllCustomers() {
        return customerRepository
                .findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(CustomerResponse::from)
                .toList();
    }

    public CustomerResponse getCustomerById(Long id) {
        Customer customer = findCustomerOrThrow(id);

        return CustomerResponse.from(customer);
    }

    @Transactional
    public CustomerResponse addCustomer(CustomerRequest request) {
        String phone = normalizePhone(request.phone());

        if (customerRepository.existsByPhone(phone)) {
            throw new ServiceException(
                    "Nomor telepon '" + phone + "' sudah digunakan."
            );
        }

        Customer customer = new Customer();

        applyRequestToCustomer(customer, request, phone);

        Customer savedCustomer =
                customerRepository.saveAndFlush(customer);

        return CustomerResponse.from(savedCustomer);
    }

    @Transactional
    public CustomerResponse updateCustomer(
            Long id,
            CustomerRequest request
    ) {
        Customer customer = findCustomerOrThrow(id);

        String phone = normalizePhone(request.phone());

        if (customerRepository.existsByPhoneAndIdNot(phone, id)) {
            throw new ServiceException(
                    "Nomor telepon '" + phone
                    + "' sudah digunakan pelanggan lain."
            );
        }

        applyRequestToCustomer(customer, request, phone);

        Customer savedCustomer =
                customerRepository.saveAndFlush(customer);

        return CustomerResponse.from(savedCustomer);
    }

    @Transactional
    public void deleteCustomer(Long id) {
        Customer customer = findCustomerOrThrow(id);

        customerRepository.delete(customer);
        customerRepository.flush();
    }

    private Customer findCustomerOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                    "ID pelanggan harus lebih dari 0."
            );
        }

        return customerRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Pelanggan dengan ID " + id
                        + " tidak ditemukan."
                ));
    }

    private void applyRequestToCustomer(
            Customer customer,
            CustomerRequest request,
            String phone
    ) {
        customer.setName(request.name().trim());
        customer.setPhone(phone);
        customer.setEmail(trimOptional(request.email()));
        customer.setActive(request.active());
    }

    private String normalizePhone(String value) {
        if (value == null || value.isBlank()) {
            throw new ServiceException(
                    "Nomor telepon wajib diisi."
            );
        }

        if (value.length() > 30) {
            throw new ServiceException(
                    "Nomor telepon maksimal 30 karakter."
            );
        }

        String phone = value.trim();

        // Periksa karakter sebelum menghapus pemisah.
        if (!phone.matches("[+0-9 ()-]+")) {
            throw new ServiceException(
                    "Nomor telepon hanya boleh berisi angka, "
                    + "tanda +, spasi, tanda kurung, dan tanda hubung."
            );
        }

        // Hapus spasi, tanda kurung, dan tanda hubung.
        phone = phone.replaceAll("[ ()-]", "");

        if (!phone.matches("\\+?[0-9]+")) {
            throw new ServiceException(
                    "Format nomor telepon tidak valid. "
                    + "Tanda + hanya boleh digunakan sekali di awal."
            );
        }

        if (phone.startsWith("+")) {
            phone = phone.substring(1);
        } else if (phone.startsWith("00")) {
            throw new ServiceException(
                    "Gunakan tanda + untuk nomor internasional."
            );
        } else if (phone.startsWith("0")) {
            phone = "62" + phone.substring(1);
        }

        if (phone.startsWith("620")) {
            throw new ServiceException(
                    "Setelah kode negara 62, "
                    + "nomor tidak boleh diawali angka 0."
            );
        }

        // Aturan format aplikasi setelah nomor dirapikan.
        if (!phone.matches("[1-9][0-9]{7,14}")) {
            throw new ServiceException(
                    "Nomor telepon harus terdiri dari "
                    + "8 sampai 15 digit setelah dirapikan."
            );
        }

        return phone;
    }

    private String trimOptional(String value) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty() ? null : result;
    }
}