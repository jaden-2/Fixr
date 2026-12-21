package com.inspaya.fixr.services.notifications;

import com.inspaya.fixr.dtos.NotificationPreferenceDto;
import com.inspaya.fixr.dtos.NotificationPreferenceUpdateRequest;
import com.inspaya.fixr.dtos.NotificationPreferencesResponse;
import com.inspaya.fixr.entities.FixrUser;
import com.inspaya.fixr.entities.FixrUserNotificationPreference;
import com.inspaya.fixr.enums.notification.NotificationChannel;
import com.inspaya.fixr.enums.notification.NotificationPriority;
import com.inspaya.fixr.repositories.FixrUserRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {
    private final FixrUserRepo userRepo;

    @Transactional(readOnly = true)
    public NotificationPreferencesResponse getPreferences(FixrUser authenticatedUser) {
        FixrUser user = loadUser(authenticatedUser);
        return new NotificationPreferencesResponse(
                toDto(user.getInAppPreference(), true),
                toDto(user.getEmailPreference(), true),
                toDto(user.getWhatsAppPreference(), false));
    }

    @Transactional
    public NotificationPreferenceDto updatePreference(FixrUser authenticatedUser, String channelName,
                                                       NotificationPreferenceUpdateRequest request) {
        FixrUser user = loadUser(authenticatedUser);
        NotificationChannel channel = parseChannel(channelName);
        FixrUserNotificationPreference preference = switch (channel) {
            case InApp -> existingOrDefault(user.getInAppPreference(), true);
            case Email -> existingOrDefault(user.getEmailPreference(), true);
            case WhatsApp -> existingOrDefault(user.getWhatsAppPreference(), false);
        };
        if (Boolean.TRUE.equals(request.subscribed())) preference.subscribe();
        else preference.unsubscribe();
        preference.updatePriority(request.priority());

        switch (channel) {
            case InApp -> user.setInAppPreference(preference);
            case Email -> user.setEmailPreference(preference);
            case WhatsApp -> user.setWhatsAppPreference(preference);
        }
        userRepo.save(user);
        return toDto(preference, false);
    }

    private FixrUser loadUser(FixrUser authenticatedUser) {
        return userRepo.findById(authenticatedUser.getUserId()).orElseThrow();
    }

    private NotificationChannel parseChannel(String channelName) {
        return switch (channelName.toLowerCase(Locale.ROOT)) {
            case "in-app", "inapp" -> NotificationChannel.InApp;
            case "email" -> NotificationChannel.Email;
            case "whatsapp", "whats-app" -> NotificationChannel.WhatsApp;
            default -> throw new IllegalArgumentException("Unsupported notification channel: " + channelName);
        };
    }

    private FixrUserNotificationPreference existingOrDefault(FixrUserNotificationPreference preference,
                                                               boolean subscribedByDefault) {
        if (preference != null) return preference;
        return subscribedByDefault
                ? new FixrUserNotificationPreference()
                : FixrUserNotificationPreference.unsubscribed(NotificationPriority.Medium);
    }

    private NotificationPreferenceDto toDto(FixrUserNotificationPreference preference,
                                             boolean subscribedByDefault) {
        FixrUserNotificationPreference effective = existingOrDefault(preference, subscribedByDefault);
        return new NotificationPreferenceDto(Boolean.TRUE.equals(effective.getIsSubscribed()), effective.getPriority());
    }
}
