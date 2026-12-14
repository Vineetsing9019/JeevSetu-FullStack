package com.jeevsetu.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;

// Spring writes the SQL for these from the method names
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findByRole(Role role);

    List<User> findAllByOrderByIdAsc();

    long countByActiveFalse();

    // active users whose saved place is inside a box around an SOS (for "New SOS near you")
    List<User> findByActiveTrueAndLatitudeBetweenAndLongitudeBetween(double minLat, double maxLat, double minLng, double maxLng);
}
