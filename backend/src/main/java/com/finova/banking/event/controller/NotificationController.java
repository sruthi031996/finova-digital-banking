package com.finova.banking.event.controller;
import com.finova.banking.common.response.ApiResponse;
import com.finova.banking.common.exception.ResourceNotFoundException;
import com.finova.banking.security.principal.FinovaUserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import java.util.*;
import java.time.Instant;
@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class NotificationController {
    private final JdbcTemplate jdbc;
    public record Notification(UUID id, String title, String message, boolean read, Instant createdAt) {}
    public record Inbox(List<Notification> items, long unreadCount) {}
    @GetMapping
    public ApiResponse<Inbox> list(@AuthenticationPrincipal FinovaUserPrincipal user) {
        var items = jdbc.query("""
            SELECT id,title,message,is_read,created_at FROM notifications
            WHERE user_id=? ORDER BY created_at DESC,id DESC LIMIT 50
            """, (rs,n) -> new Notification(rs.getObject("id",UUID.class),rs.getString("title"),
                rs.getString("message"),rs.getBoolean("is_read"),rs.getTimestamp("created_at").toInstant()),user.getUserId());
        Long count=jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id=? AND NOT is_read",Long.class,user.getUserId());
        return ApiResponse.success("Notifications retrieved",new Inbox(items,count));
    }
    @PatchMapping("/{id}/read")
    @Transactional
    public ApiResponse<Void> read(@AuthenticationPrincipal FinovaUserPrincipal user,@PathVariable UUID id) {
        int changed=jdbc.update("UPDATE notifications SET is_read=true, read_at=COALESCE(read_at,NOW()) WHERE id=? AND user_id=?",id,user.getUserId());
        if(changed==0) throw new ResourceNotFoundException("Notification not found");
        return ApiResponse.success("Notification marked as read",null);
    }
}
