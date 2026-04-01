package com.uber.Uber.service;

import com.uber.Uber.dto.RideRequest;
import com.uber.Uber.dto.RideResponse;
import com.uber.Uber.model.*;
import com.uber.Uber.repository.DriverRepository;
import com.uber.Uber.repository.RideRepository;
import com.uber.Uber.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RideService {

    private final RideRepository rideRepository;
    private final UserRepository userRepository;
    private final DriverRepository driverRepository;
    private final KafkaTemplate<String,Object> kafkaTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${kafka.topics.ride-requests}")
    private String rideRequestTopic;

    @Value("${kafka.topics.ride-status}")
    private String rideStatusTopic;

    @Transactional
    public @Nullable RideResponse requestRide(String riderEmail, RideRequest request) {
        User rider = userRepository.findByEmail(riderEmail)
                .orElseThrow(() -> new RuntimeException("Rider not found"));

        // Check for existing active ride
        rideRepository.findByRiderAndStatus(rider, RideStatus.REQUESTED).ifPresent(r -> { throw new RuntimeException("You already have an active ride request"); });

        Ride ride = Ride.builder()
                .rider(rider)
                .pickupLatitude(request.getPickupLatitude())
                .pickupLongitude(request.getPickupLongitude())
                .pickupAddress(request.getPickupAddress())
                .dropLatitude(request.getDropLatitude())
                .dropLongitude(request.getDropLongitude())
                .dropAddress(request.getDropAddress())
                .status(RideStatus.REQUESTED)
                .fare(calculateFare(request.getPickupLatitude(), request.getPickupLongitude(),
                        request.getDropLatitude(), request.getDropLongitude()))
                .build();

        ride = rideRepository.save(ride);

        // Publish to Kafka
        kafkaTemplate.send(rideRequestTopic, ride.getId().toString(), ride);

        // Broadcast to all available drivers via WebSocket
        messagingTemplate.convertAndSend("/topic/ride-requests", mapToResponse(ride));

        return mapToResponse(ride);
    }

    private @Nullable RideResponse mapToResponse(Ride ride) {
        RideResponse.RideResponseBuilder builder = RideResponse.builder()
                .id(ride.getId())
                .riderId(ride.getRider().getId())
                .riderName(ride.getRider().getFullName())
                .pickupLatitude(ride.getPickupLatitude())
                .pickupLongitude(ride.getPickupLongitude())
                .pickupAddress(ride.getPickupAddress())
                .dropLatitude(ride.getDropLatitude())
                .dropLongitude(ride.getDropLongitude())
                .dropAddress(ride.getDropAddress())
                .status(ride.getStatus())
                .fare(ride.getFare())
                .distanceKm(ride.getDistanceKm())
                .requestedAt(ride.getRequestedAt())
                .acceptedAt(ride.getAcceptedAt())
                .startedAt(ride.getStartedAt())
                .completedAt(ride.getCompletedAt());

        if (ride.getDriver() != null) {
            builder.driverId(ride.getDriver().getId())
                    .driverName(ride.getDriver().getUser().getFullName())
                    .driverPhone(ride.getDriver().getUser().getPhone())
                    .vehicleModel(ride.getDriver().getVehicleModel())
                    .vehiclePlate(ride.getDriver().getVehiclePlate());
        }

        return builder.build();
    }

    private double calculateFare(double pickLat, double pickLng, double dropLat, double dropLng) {
        double R = 6371;
        double dLat = Math.toRadians(dropLat - pickLat);
        double dLon = Math.toRadians(dropLng - pickLng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(pickLat)) * Math.cos(Math.toRadians(dropLat)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double distanceKm = R * c;
        double baseFare = 2.5;
        double perKmRate = 1.5;
        return Math.round((baseFare + (distanceKm * perKmRate)) * 100.0) / 100.0;
    }

    @Transactional
    public @Nullable RideResponse acceptRide(Long rideId, String driverEmail) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new RuntimeException("Ride not found"));

        if (ride.getStatus() != RideStatus.REQUESTED) {
            throw new RuntimeException("Ride is no longer available");
        }

        User driverUser = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new RuntimeException("Driver not found"));

        Driver driver = (Driver) driverRepository.findByUser(driverUser)
                .orElseThrow(() -> new RuntimeException("Driver profile not found"));

        ride.setDriver(driver);
        ride.setStatus(RideStatus.ACCEPTED);
        ride.setAcceptedAt(LocalDateTime.now());
        driver.setStatus(DriverStatus.ON_TRIP);

        driverRepository.save(driver);
        ride = rideRepository.save(ride);

        RideResponse response = mapToResponse(ride);
        kafkaTemplate.send(rideStatusTopic, rideId.toString(), response);
        messagingTemplate.convertAndSendToUser(ride.getRider().getEmail(), "/queue/ride-status", response);

        return response;
    }

    @Transactional
    public @Nullable RideResponse startRide(Long rideId, String driverEmail) {
        Ride ride = getRideForDriver(rideId, driverEmail);
        ride.setStatus(RideStatus.IN_PROGRESS);
        ride.setStartedAt(LocalDateTime.now());
        ride = rideRepository.save(ride);

        RideResponse response = mapToResponse(ride);
        kafkaTemplate.send(rideStatusTopic, rideId.toString(), response);
        messagingTemplate.convertAndSendToUser(ride.getRider().getEmail(), "/queue/ride-status", response);
        return response;
    }

    private Ride getRideForDriver(Long rideId, String driverEmail) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new RuntimeException("Ride not found"));
        User driverUser = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new RuntimeException("Driver not found"));
        Driver driver = driverRepository.findByUser(driverUser)
                .orElseThrow(() -> new RuntimeException("Driver profile not found"));

        if (!Objects.equals(ride.getDriver().getId(), driver.getId())) {
            throw new RuntimeException("Not authorized to update this ride");
        }
        return ride;
    }

    public @Nullable RideResponse completeRide(Long rideId, String driverEmail) {
        Ride ride = getRideForDriver(rideId, driverEmail);
        ride.setStatus(RideStatus.COMPLETED);
        ride.setCompletedAt(LocalDateTime.now());
        ride.getDriver().setStatus(DriverStatus.ONLINE);
        ride.getDriver().setTotalRides(ride.getDriver().getTotalRides() + 1);

        driverRepository.save(ride.getDriver());
        ride = rideRepository.save(ride);

        RideResponse response = mapToResponse(ride);
        kafkaTemplate.send(rideStatusTopic, rideId.toString(), response);
        messagingTemplate.convertAndSendToUser(ride.getRider().getEmail(), "/queue/ride-status", response);
        return response;
    }

    @Transactional
    public @Nullable RideResponse cancelRide(Long rideId, String userEmail) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new RuntimeException("Ride not found"));

        ride.setStatus(RideStatus.CANCELLED);
        if (ride.getDriver() != null) {
            ride.getDriver().setStatus(DriverStatus.ONLINE);
            driverRepository.save(ride.getDriver());
        }

        ride = rideRepository.save(ride);
        RideResponse response = mapToResponse(ride);
        kafkaTemplate.send(rideStatusTopic, rideId.toString(), response);
        return response;
    }

    public @Nullable List<RideResponse> getRideHistory(String userEmail, Role role) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (role == Role.DRIVER) {
            Driver driver = driverRepository.findByUser(user)
                    .orElseThrow(() -> new RuntimeException("Driver not found"));
            return rideRepository.findByDriverOrderByRequestedAtDesc(driver)
                    .stream().map(this::mapToResponse).collect(Collectors.toList());
        } else {
            return rideRepository.findByRiderOrderByRequestedAtDesc(user)
                    .stream().map(this::mapToResponse).collect(Collectors.toList());
        }
    }

    public @Nullable List<RideResponse> getAllRides() {
        return rideRepository.findAll().stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public @Nullable List<RideResponse> getAvailableRides() {
        return rideRepository.findByStatus(RideStatus.REQUESTED)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }
}
