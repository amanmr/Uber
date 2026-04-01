package com.uber.Uber.repository;

import com.uber.Uber.model.Driver;
import com.uber.Uber.model.Ride;
import com.uber.Uber.model.RideStatus;
import com.uber.Uber.model.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Arrays;
import java.util.Optional;

public interface RideRepository extends JpaRepository<Ride, Long> {
    Optional<Ride> findByRiderAndStatus(User rider, RideStatus status);
    List<Ride> findByDriverOrderByRequestedAtDesc(Driver driver);

    List<Ride> findByRiderOrderByRequestedAtDesc(User user);

    List<Ride> findByStatus(RideStatus rideStatus);
}
