package com.uber.Uber.controller;

import ch.qos.logback.core.net.SyslogOutputStream;
import com.uber.Uber.dto.RideRequest;
import com.uber.Uber.dto.RideResponse;
import com.uber.Uber.model.Role;
import com.uber.Uber.service.RideService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rides")
@RequiredArgsConstructor
public class RideController {
    private final RideService rideService;

    @PostMapping("/request")
    @PreAuthorize("hasRole('RIDER')")
    public ResponseEntity<RideResponse> requestRide(@RequestBody RideRequest request, Authentication authentication){
        return ResponseEntity.ok(rideService.requestRide(authentication.getName(), request));
    }

    @PostMapping("{rideID}/accept")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<RideResponse> acceptRide(@PathVariable Long rideID, Authentication authentication){
        return ResponseEntity.ok(rideService.acceptRide(rideID, authentication.getName()));
    }

    @PostMapping("{rideID}/start")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<RideResponse> startRide(@PathVariable Long rideID, Authentication authentication){
        return ResponseEntity.ok(rideService.startRide(rideID, authentication.getName()));
    }

    @PostMapping("{rideID}/complete")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<RideResponse> completeRide(@PathVariable Long rideID, Authentication authentication){
        return ResponseEntity.ok(rideService.completeRide(rideID, authentication.getName()));
    }

    @PostMapping("{rideID}/cancel")
    public ResponseEntity<RideResponse> cancelRide(@PathVariable Long rideID, Authentication authentication){
        return ResponseEntity.ok(rideService.cancelRide(rideID, authentication.getName()));
    }

    @GetMapping("/history")
    public ResponseEntity<List<RideResponse>> getRideHistory(Authentication authentication) {
        System.out.println(authentication.getAuthorities());
        System.out.println(authentication);
        boolean isDriver = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_DRIVER"));
        return ResponseEntity.ok(rideService.getRideHistory(authentication.getName(),
                isDriver ? Role.DRIVER : Role.RIDER));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<RideResponse>> getAllRides() {
        return ResponseEntity.ok(rideService.getAllRides());
    }

    @GetMapping("/available")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<List<RideResponse>> getAvailableRides() {
        return ResponseEntity.ok(rideService.getAvailableRides());
    }



}
