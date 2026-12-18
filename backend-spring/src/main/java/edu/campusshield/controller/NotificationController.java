package edu.campusshield.controller;

import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.security.AppPrincipal;
import edu.campusshield.service.NotificationService;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public Map<String, Object> listNotifications(
            Authentication authentication,
            @RequestParam(name = "limit", defaultValue = "50") int limit,
            @RequestParam(name = "offset", defaultValue = "0") int offset,
            @RequestParam(name = "unread_only", defaultValue = "false") String unreadRaw) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        int boundedLimit = Math.max(1, Math.min(100, limit));
        int boundedOffset = Math.max(0, offset);
        boolean unreadOnly = "true".equalsIgnoreCase(unreadRaw)
                || "1".equals(unreadRaw)
                || "yes".equalsIgnoreCase(unreadRaw);

        NotificationService.NotificationsPage page = notificationService.listForUser(
                principal.userId(), unreadOnly, boundedLimit, boundedOffset);

        var serialized = page.items().stream()
                .map(ResponseSerializer::notification)
                .toList();
        Map<String, Object> body = ResponseSerializer.paginated(
                serialized, page.total(), boundedLimit, boundedOffset);
        body.put("unread_count", page.unreadCount());
        return body;
    }

    @PostMapping("/{notification_id}/read")
    public ResponseEntity<Void> markRead(
            Authentication authentication,
            @PathVariable("notification_id") String notificationIdRaw) {
        AppPrincipal principal = AuthController.requireAppPrincipal(authentication);
        UUID notificationId;
        try {
            notificationId = UUID.fromString(notificationIdRaw);
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.malformed("notification_id must be a UUID.");
        }
        notificationService.markRead(notificationId, principal.userId());
        return ResponseEntity.noContent().build();
    }
}
