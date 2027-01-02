package com.watchdog.web;

import com.watchdog.model.AlertChannel;
import com.watchdog.repo.AlertChannelRepository;
import com.watchdog.security.AuthUser;
import com.watchdog.service.AlertService;
import com.watchdog.web.Dtos.AlertChannelRequest;
import com.watchdog.web.Dtos.ChannelView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private static final int MAX_CHANNELS = 10;
    private static final Pattern CHAT_ID = Pattern.compile("^-?\\d{5,20}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final AlertChannelRepository channels;
    private final AlertService alerts;

    @GetMapping
    public List<ChannelView> list(@AuthenticationPrincipal AuthUser user) {
        return channels.findByOwnerIdOrderByIdAsc(user.id()).stream().map(ChannelView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChannelView create(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AlertChannelRequest req) {
        AlertChannel.Type type;
        try {
            type = AlertChannel.Type.valueOf(req.type().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type must be TELEGRAM or EMAIL");
        }

        String destination = req.destination().trim();
        if (type == AlertChannel.Type.EMAIL) {
            destination = destination.toLowerCase();
            if (!EMAIL.matcher(destination).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email address");
            }
        } else if (!CHAT_ID.matcher(destination).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Telegram chat ID must be a number, for example 123456789");
        }

        if (channels.countByOwnerId(user.id()) >= MAX_CHANNELS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can add up to " + MAX_CHANNELS + " channels");
        }
        if (channels.existsByOwnerIdAndTypeAndDestination(user.id(), type, destination)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This channel is already added");
        }

        AlertChannel channel = new AlertChannel();
        channel.setOwnerId(user.id());
        channel.setType(type);
        channel.setDestination(destination);
        return ChannelView.of(channels.save(channel));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        channels.delete(findOwned(id, user));
    }

    @PostMapping("/{id}/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void test(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        AlertChannel channel = findOwned(id, user);
        try {
            alerts.sendTest(channel);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    e.getMessage() == null ? "Could not send the test alert" : e.getMessage());
        }
    }

    private AlertChannel findOwned(Long id, AuthUser user) {
        return channels.findByIdAndOwnerId(id, user.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Channel not found"));
    }
}
