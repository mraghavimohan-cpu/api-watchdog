package com.watchdog.web;

import com.watchdog.model.Incident;
import com.watchdog.repo.IncidentRepository;
import com.watchdog.security.AuthUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IncidentControllerTest {

    @Mock IncidentRepository incidents;
    @InjectMocks IncidentController controller;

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

    private Incident incident(Long id, Instant start, Instant end) {
        Incident i = new Incident();
        i.setId(id);
        i.setMonitorId(10L);
        i.setOwnerId(1L);
        i.setMonitorName("Shop");
        i.setMonitorUrl("https://shop.example.com");
        i.setStartedAt(start);
        i.setResolvedAt(end);
        return i;
    }

    @Test
    void listsOngoingAndResolvedIncidents() throws Exception {
        Incident ongoing = incident(2L, Instant.now().minusSeconds(60), null);
        Incident resolved = incident(1L, Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-01T10:05:00Z"));
        when(incidents.findTop100ByOwnerIdOrderByStartedAtDesc(1L)).thenReturn(List.of(ongoing, resolved));

        mvc.perform(get("/api/incidents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ongoing").value(true))
                .andExpect(jsonPath("$[1].ongoing").value(false))
                .andExpect(jsonPath("$[1].durationSeconds").value(300))
                .andExpect(jsonPath("$[1].monitorName").value("Shop"));
    }
}