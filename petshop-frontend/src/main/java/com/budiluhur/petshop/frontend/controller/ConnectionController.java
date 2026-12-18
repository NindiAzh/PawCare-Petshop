package com.budiluhur.petshop.frontend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.client.RestClientException;

import com.budiluhur.petshop.frontend.process.HealthProcess;

@Controller
public class ConnectionController {

    private final HealthProcess healthProcess;

    public ConnectionController(HealthProcess healthProcess) {
        this.healthProcess = healthProcess;
    }

    @GetMapping("/cek-backend")
    public String checkBackend(Model model) {

        try {
            String response = healthProcess.getBackendStatus();

            model.addAttribute("backendResponse", response);
            model.addAttribute(
                    "message",
                    "Frontend berhasil menerima respons backend."
            );

        } catch (RestClientException ex) {
            model.addAttribute(
                    "message",
                    "Gagal mengambil respons backend. "
                    + "Periksa server backend pada port 8090 "
                    + "dan alamat API."
            );
        }

        return "cek-backend";
    }
}