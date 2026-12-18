package com.budiluhur.petshop.backend.service;

import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.GroomingServiceRequest;
import com.budiluhur.petshop.backend.dto.GroomingServiceResponse;
import com.budiluhur.petshop.backend.entity.GroomingServiceEntity;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.repository.GroomingServiceRepository;

@Service
@Transactional(readOnly = true)
public class GroomingServiceService {

    private final GroomingServiceRepository groomingServiceRepository;

    public GroomingServiceService(
            GroomingServiceRepository groomingServiceRepository
    ) {
        this.groomingServiceRepository = groomingServiceRepository;
    }

    public List<GroomingServiceResponse> getAllServices() {
        return groomingServiceRepository
                .findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(GroomingServiceResponse::from)
                .toList();
    }

    public GroomingServiceResponse getServiceById(Long id) {
        GroomingServiceEntity service = findServiceOrThrow(id);

        return GroomingServiceResponse.from(service);
    }

    @Transactional
    public GroomingServiceResponse addService(
            GroomingServiceRequest request
    ) {
        String serviceCode =
                normalizeServiceCode(request.serviceCode());

        if (groomingServiceRepository.existsByServiceCode(serviceCode)) {
            throw new ServiceException(
                    "Kode layanan '" + serviceCode
                    + "' sudah digunakan."
            );
        }

        GroomingServiceEntity service =
                new GroomingServiceEntity();

        applyRequestToService(service, request, serviceCode);

        GroomingServiceEntity savedService =
                groomingServiceRepository.saveAndFlush(service);

        return GroomingServiceResponse.from(savedService);
    }

    @Transactional
    public GroomingServiceResponse updateService(
            Long id,
            GroomingServiceRequest request
    ) {
        GroomingServiceEntity service = findServiceOrThrow(id);

        String serviceCode =
                normalizeServiceCode(request.serviceCode());

        if (groomingServiceRepository
                .existsByServiceCodeAndIdNot(serviceCode, id)) {
            throw new ServiceException(
                    "Kode layanan '" + serviceCode
                    + "' sudah digunakan layanan lain."
            );
        }

        applyRequestToService(service, request, serviceCode);

        GroomingServiceEntity savedService =
                groomingServiceRepository.saveAndFlush(service);

        return GroomingServiceResponse.from(savedService);
    }

    @Transactional
    public void deleteService(Long id) {
        GroomingServiceEntity service = findServiceOrThrow(id);

        groomingServiceRepository.delete(service);
        groomingServiceRepository.flush();
    }

    private GroomingServiceEntity findServiceOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                    "ID layanan harus lebih dari 0."
            );
        }

        return groomingServiceRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Layanan grooming dengan ID " + id
                        + " tidak ditemukan."
                ));
    }

    private String normalizeServiceCode(String value) {
        if (value == null || value.isBlank()) {
            throw new ServiceException(
                    "Kode layanan wajib diisi."
            );
        }

        String serviceCode =
                value.trim().toUpperCase(Locale.ROOT);

        if (serviceCode.length() > 50) {
            throw new ServiceException(
                    "Kode layanan maksimal 50 karakter "
                    + "setelah dirapikan."
            );
        }

        return serviceCode;
    }

    private void applyRequestToService(
            GroomingServiceEntity service,
            GroomingServiceRequest request,
            String serviceCode
    ) {
        service.setServiceCode(serviceCode);
        service.setName(request.name().trim());
        service.setPetType(request.petType());

        service.setPrice(
                request.price().setScale(
                        2,
                        RoundingMode.UNNECESSARY
                )
        );

        service.setDescription(
                trimOptional(request.description())
        );

        service.setActive(request.active());
    }

    private String trimOptional(String value) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty() ? null : result;
    }
}