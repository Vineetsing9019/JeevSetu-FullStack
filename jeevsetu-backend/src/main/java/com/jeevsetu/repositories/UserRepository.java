package com.jeevsetu.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.jeevsetu.models.Role;

import jakarta.persistence.LockModeType;
import com.jeevsetu.models.User;

// Spring writes the SQL for these from the method names
public interface UserRepository extends JpaRepository<User, Long> {

    // Emails are always saved in lower case (Forms.cleanEmail), so this is an exact match
    // and the database can use the unique index on email. Pass a lower-case email.
    Optional<User> findByEmail(String email);

    List<User> findByRole(Role role);

    // Admin's users list, one page at a time, searched by the database.
    // q = "%text%" in lower case ("%%" = everyone), typed = the text itself.
    // The name always counts. A part of the email or phone counts only when allDetails is true or the account
    // is a sample one: on the public demo real people's email and phone are hidden, so they must not be
    // findable piece by piece. A whole phone number always finds its owner.
    @Query("select u from User u where lower(u.name) like :q"
            + " or ((lower(u.email) like :q or u.phone like :q) and (:allDetails = true or u.demoAccount = true))"
            + " or u.phone = :typed order by u.id")
    List<User> searchForAdmin(@Param("q") String q, @Param("typed") String typed,
            @Param("allDetails") boolean allDetails, Pageable page);

    long countByActiveFalse();

    // SELECT ... FOR UPDATE: other transactions that ask for the same row wait until this one ends
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") Long id);

    // Active users whose saved place is inside a box around an SOS (for "New SOS near you").
    // Only 3 columns come back as rows of [id, latitude, longitude]: no names, emails or password hashes are loaded.
    @Query("select u.id, u.latitude, u.longitude from User u where u.active = true"
            + " and u.latitude between :minLat and :maxLat and u.longitude between :minLng and :maxLng")
    List<Object[]> findPlacesInBox(@Param("minLat") double minLat, @Param("maxLat") double maxLat,
            @Param("minLng") double minLng, @Param("maxLng") double maxLng);
}
