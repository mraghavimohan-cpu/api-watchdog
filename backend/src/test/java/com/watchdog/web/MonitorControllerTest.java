package com.watchdog.web;

import com.watchdog.model.Monitor;
import com.watchdog.repo.CheckResultRepository;
import com.watchdog.repo.MonitorRepository;
import com.watchdog.security.AuthUser;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.watchdog.repo.IncidentRepository;

@ExtendWith(MockitoExtension.class)
class MonitorControllerTest {

    @Mock MonitorRepository monitors;
    @Mock CheckResultRepository results;
    @InjectMocks MonitorController controller;
    @Mock IncidentRepository incidents;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        // Pretend user 1 is logged in.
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

    @Test
    void createsAMonitorOwnedByTheLoggedInUser() throws Exception {
        when(monitors.save(any(Monitor.class))).thenAnswer(inv -> {
            Monitor m = inv.getArgument(0);
            m.setId(1L);
            return m;
        });

        mvc.perform(post("/api/monitors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Google DNS","url":"http://8.8.8.8","intervalSeconds":60,"expectedStatus":200}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("UNKNOWN"));

        verify(monitors).save(argThat(m -> Long.valueOf(1L).equals(m.getOwnerId())));
    }

    @Test
    void rejectsPrivateUrlsWith400AndSavesNothing() throws Exception {
        mvc.perform(post("/api/monitors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Local","url":"http://127.0.0.1:8080","intervalSeconds":60,"expectedStatus":200}
                                """))
                .andExpect(status().isBadRequest());

        verify(monitors, never()).save(any());
    }

    @Test
    void rejectsIntervalsShorterThan30Seconds() throws Exception {
        mvc.perform(post("/api/monitors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Fast","url":"http://8.8.8.8","intervalSeconds":5,"expectedStatus":200}
                                """))
                .andExpect(status().isBadRequest());

        verify(monitors, never()).save(any());
    }

    @Test
    void listsOnlyTheLoggedInUsersMonitors() throws Exception {
        Monitor m = new Monitor();
        m.setId(7L);
        m.setName("Site");
        m.setUrl("https://example.com");
        when(monitors.findByOwnerId(1L)).thenReturn(List.of(m));

        mvc.perform(get("/api/monitors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].name").value("Site"))
                .andExpect(jsonPath("$[0].uptime24h").value(100.0));
    }

    @Test
    void togglingAMonitorThatIsNotYoursReturns404() throws Exception {
        when(monitors.findByIdAndOwnerId(99L, 1L)).thenReturn(Optional.empty());

        mvc.perform(patch("/api/monitors/99/toggle"))
                .andExpect(status().isNotFound());
    }

    @Test
    void togglePausesAnActiveMonitor() throws Exception {
        Monitor m = new Monitor();
        m.setId(3L);
        m.setActive(true);
        when(monitors.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(m));
        when(monitors.save(any(Monitor.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(patch("/api/monitors/3/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void deleteRemovesTheMonitorAndItsHistory() throws Exception {
        Monitor m = new Monitor();
        m.setId(5L);
        when(monitors.findByIdAndOwnerId(5L, 1L)).thenReturn(Optional.of(m));

        mvc.perform(delete("/api/monitors/5"))
                .andExpect(status().isNoContent());

        verify(results).deleteByMonitorId(5L);
        verify(monitors).delete(m);
        verify(incidents).deleteByMonitorId(5L);
    }

    @Test
    void cannotDeleteSomeoneElsesMonitor() throws Exception {
        when(monitors.findByIdAndOwnerId(8L, 1L)).thenReturn(Optional.empty());

        mvc.perform(delete("/api/monitors/8"))
                .andExpect(status().isNotFound());

        verify(results, never()).deleteByMonitorId(any());
        verify(monitors, never()).delete(any());
    }

    @Test
    void summaryWithNoMonitorsIsAllZerosAndFullUptime() throws Exception {
        when(monitors.findByOwnerId(1L)).thenReturn(List.of());

        mvc.perform(get("/api/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.uptime24h").value(100.0))
                .andExpect(jsonPath("$.avgResponseMs").value(0));
    }
}