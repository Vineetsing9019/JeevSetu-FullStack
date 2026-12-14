package com.jeevsetu.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jeevsetu.dto.Dtos.NotificationDto;
import com.jeevsetu.models.Notification;
import com.jeevsetu.models.Role;
import com.jeevsetu.models.User;
import com.jeevsetu.repositories.NotificationRepository;
import com.jeevsetu.repositories.UserRepository;

// The bell: small in-app messages. React asks for the count every 30 seconds (no push service).
@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    public void notify(User user, String message, String link) {
        if (user == null) {
            return;
        }
        // the column holds 200 characters
        String text = message.length() > 200 ? message.substring(0, 197) + "..." : message;
        notificationRepository.save(new Notification(user, text, link));
    }

    // send the same message to every admin
    public void notifyAdmins(String message, String link) {
        for (User admin : userRepository.findByRole(Role.ADMIN)) {
            notify(admin, message, link);
        }
    }

    public List<NotificationDto> list(User user) {
        List<NotificationDto> result = new ArrayList<>();
        for (Notification n : notificationRepository.findTop50ByUserIdOrderByIdDesc(user.getId())) {
            result.add(new NotificationDto(n.getId(), n.getMessage(), n.getLink(), n.isSeen(), n.getCreatedAt()));
        }
        return result;
    }

    public long countUnseen(User user) {
        return notificationRepository.countByUserIdAndSeenFalse(user.getId());
    }

    @Transactional
    public void markAllSeen(User user) {
        List<Notification> unseen = notificationRepository.findByUserIdAndSeenFalse(user.getId());
        for (Notification n : unseen) {
            n.setSeen(true);
        }
        notificationRepository.saveAll(unseen);
    }
}
