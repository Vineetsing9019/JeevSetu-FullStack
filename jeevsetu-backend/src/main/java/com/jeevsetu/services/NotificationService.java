package com.jeevsetu.services;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jeevsetu.dto.Dtos.NotificationDto;
import com.jeevsetu.models.Notification;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.NotificationRepository;
import com.jeevsetu.repositories.RescueCaseRepository;
import com.jeevsetu.repositories.UserRepository;

// The bell: small in-app messages. React asks for the count every 30 seconds (no push service).
@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RescueCaseRepository caseRepository;

    public void notify(User user, String message, String link) {
        if (user == null) {
            return;
        }
        notificationRepository.save(new Notification(user, cut(message), link));
    }

    // Many notifications at once ("New SOS near you" for everyone nearby): userIds.get(i) gets messages.get(i).
    // They go to the database as ONE batch (JDBC batch insert) instead of one INSERT and one round trip per person.
    // JPA can't batch these rows (the id is made by the database, IDENTITY), so this uses plain JDBC.
    // It runs inside the caller's transaction, like everything else.
    public void notifyMany(List<Long> userIds, List<String> messages, String link) {
        if (userIds.isEmpty()) {
            return;
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now().withNano(0));
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < userIds.size(); i++) {
            rows.add(new Object[] { userIds.get(i), cut(messages.get(i)), link, false, now });
        }
        jdbc.batchUpdate("insert into notifications (user_id, message, link, seen, created_at) values (?, ?, ?, ?, ?)", rows);
    }

    // notifications older than this are deleted; returns how many
    @Transactional
    public int deleteOlderThan(LocalDateTime before) {
        return notificationRepository.deleteOlderThan(before);
    }

    // the column holds 200 characters
    private static String cut(String message) {
        return message.length() > 200 ? message.substring(0, 197) + "..." : message;
    }

    // send the same message to every admin
    public void notifyAdmins(String message, String link) {
        for (User admin : userRepository.findByRole(Role.ADMIN)) {
            notify(admin, message, link);
        }
    }

    // The newest 50, each with the status NOW of the SOS it opens (so the bell can show "Safe" on an old alert).
    // The statuses of all those SOS are read with one query.
    public List<NotificationDto> list(User user) {
        List<Notification> newest = notificationRepository.findTop50ByUserIdOrderByIdDesc(user.getId());
        List<Long> caseIds = new ArrayList<>();
        for (Notification n : newest) {
            Long id = caseId(n.getLink());
            if (id != null && !caseIds.contains(id)) {
                caseIds.add(id);
            }
        }
        Map<Long, String> statusById = new HashMap<>();
        if (!caseIds.isEmpty()) {
            for (Object[] row : caseRepository.findStatusByIds(caseIds)) {
                statusById.put((Long) row[0], row[1].toString());
            }
        }
        List<NotificationDto> result = new ArrayList<>();
        for (Notification n : newest) {
            result.add(new NotificationDto(n.getId(), n.getMessage(), n.getLink(), n.isSeen(), n.getCreatedAt(),
                    statusById.get(caseId(n.getLink()))));
        }
        return result;
    }

    // "/case/42" -> 42; any other link -> null
    static Long caseId(String link) {
        if (link == null || !link.startsWith("/case/")) {
            return null;
        }
        try {
            return Long.valueOf(link.substring("/case/".length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public long countUnseen(User user) {
        return notificationRepository.countByUserIdAndSeenFalse(user.getId());
    }

    @Transactional
    public void markAllSeen(User user) {
        notificationRepository.markAllSeen(user.getId());
    }
}
