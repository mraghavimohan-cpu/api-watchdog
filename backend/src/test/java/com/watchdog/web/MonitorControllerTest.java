package com.watchdog.web;

import com.watchdog.model.Monitor;
import com.watchdog.repo.CheckResultRepository;
import com.watchdog.repo.MonitorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MonitorControllerTest {

    @Mock MonitorRepository monitors;
    @Mock CheckResultRepository results;
    @InjectMocks MonitorController controller;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void createsAMonitorForAPublicUrl() throws Exception {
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
                .andExpect(jsonPath("$.name").value("Google DNS"))
                .andExpect(jsonPath("$.status").value("UNKNOWN"));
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
    void rejectsAMissingName() throws Exception {
        mvc.perform(post("/api/monitors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","url":"http://8.8.8.8","intervalSeconds":60,"expectedStatus":200}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsMonitors() throws Exception {
        Monitor m = new Monitor();
        m.setId(7L);
        m.setName("Site");
        m.setUrl("https://example.com");
        when(monitors.findAll()).thenReturn(List.of(m));

        mvc.perform(get("/api/monitors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].name").value("Site"))
                .andExpect(jsonPath("$[0].uptime24h").value(100.0));
    }

    @Test
    void togglingAnUnknownMonitorReturns404() throws Exception {
        when(monitors.findById(99L)).thenReturn(Optional.empty());

        mvc.perform(patch("/api/monitors/99/toggle"))
                .andExpect(status().isNotFound());
    }

    @Test
    void togglePausesAnActiveMonitor() throws Exception {
        Monitor m = new Monitor();
        m.setId(3L);
        m.setActive(true);
        when(monitors.findById(3L)).thenReturn(Optional.of(m));
        when(monitors.save(any(Monitor.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(patch("/api/monitors/3/toggle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void deleteRemovesTheMonitorAndItsHistory() throws Exception {
        mvc.perform(delete("/api/monitors/5"))
                .andExpect(status().isNoContent());

        verify(results).deleteByMonitorId(5L);
        verify(monitors).deleteById(5L);
    }

    @Test
    void summaryWithNoDataIsAllZerosAndFullUptime() throws Exception {
        when(monitors.findAll()).thenReturn(List.of());

        mvc.perform(get("/api/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.uptime24h").value(100.0))
                .andExpect(jsonPath("$.avgResponseMs").value(0));
    }
}