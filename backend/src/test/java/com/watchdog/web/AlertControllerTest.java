package com.watchdog.web;

import com.watchdog.model.AlertChannel;
import com.watchdog.repo.AlertChannelRepository;
import com.watchdog.security.AuthUser;
import com.watchdog.service.AlertService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AlertControllerTest {

    @Mock AlertChannelRepository channels;
    @Mock AlertService alerts;
    @InjectMocks AlertController controller;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new AuthUser(1L, "me@test.com"), null, List.of()));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private String body(String type, String destination) {
        return "{\"type\":\"" + type + "\",\"destination\":\"" + destination + "\"}";
    }

    private AlertChannel channel(Long id, AlertChannel.Type type, String destination) {
        AlertChannel c = new AlertChannel();
        c.setId(id);
        c.setOwnerId(1L);
        c.setType(type);
        c.setDestination(destination);
        return c;
    }

    @Test
    void addsATelegramChannelForTheLoggedInUser() throws Exception {
        when(channels.save(any(AlertChannel.class))).thenAnswer(inv -> {
            AlertChannel c = inv.getArgument(0);
            c.setId(4L);
            return c;
        });

        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("TELEGRAM", "123456789")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.type").value("TELEGRAM"))
                .andExpect(jsonPath("$.destination").value("123456789"));

        verify(channels).save(argThat(c -> Long.valueOf(1L).equals(c.getOwnerId())));
    }

    @Test
    void storesEmailAddressesInLowerCase() throws Exception {
        when(channels.save(any(AlertChannel.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("EMAIL", "Me@Test.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.destination").value("me@test.com"));
    }

    @Test
    void rejectsATelegramUsernameInsteadOfANumericChatId() throws Exception {
        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("TELEGRAM", "@mychannel")))
                .andExpect(status().isBadRequest());

        verify(channels, never()).save(any());
    }

    @Test
    void rejectsAnInvalidEmail() throws Exception {
        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("EMAIL", "nope")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAnUnknownChannelType() throws Exception {
        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("SMS", "123456")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsADuplicateChannel() throws Exception {
        when(channels.existsByOwnerIdAndTypeAndDestination(1L, AlertChannel.Type.TELEGRAM, "123456789"))
                .thenReturn(true);

        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("TELEGRAM", "123456789")))
                .andExpect(status().isConflict());
    }

    @Test
    void limitsHowManyChannelsAUserCanAdd() throws Exception {
        when(channels.countByOwnerId(1L)).thenReturn(10L);

        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(body("TELEGRAM", "123456789")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsTheUsersChannels() throws Exception {
        when(channels.findByOwnerIdOrderByIdAsc(1L))
                .thenReturn(List.of(channel(2L, AlertChannel.Type.EMAIL, "me@test.com")));

        mvc.perform(get("/api/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].type").value("EMAIL"));
    }

    @Test
    void deletesOwnChannel() throws Exception {
        AlertChannel c = channel(3L, AlertChannel.Type.EMAIL, "me@test.com");
        when(channels.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(c));

        mvc.perform(delete("/api/alerts/3")).andExpect(status().isNoContent());

        verify(channels).delete(c);
    }

    @Test
    void cannotDeleteSomeoneElsesChannel() throws Exception {
        when(channels.findByIdAndOwnerId(9L, 1L)).thenReturn(Optional.empty());

        mvc.perform(delete("/api/alerts/9")).andExpect(status().isNotFound());

        verify(channels, never()).delete(any());
    }

    @Test
    void testAlertSucceeds() throws Exception {
        AlertChannel c = channel(3L, AlertChannel.Type.TELEGRAM, "123456789");
        when(channels.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(c));

        mvc.perform(post("/api/alerts/3/test")).andExpect(status().isNoContent());

        verify(alerts).sendTest(c);
    }

    @Test
    void testAlertFailureIsReportedAsBadGateway() throws Exception {
        AlertChannel c = channel(3L, AlertChannel.Type.TELEGRAM, "123456789");
        when(channels.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(c));
        doThrow(new IllegalStateException("Telegram is not configured")).when(alerts).sendTest(any(AlertChannel.class));

        mvc.perform(post("/api/alerts/3/test")).andExpect(status().isBadGateway());
    }
}