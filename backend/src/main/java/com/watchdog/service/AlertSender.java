package com.watchdog.service;

import com.watchdog.model.AlertChannel;

public interface AlertSender {
    AlertChannel.Type type();

    void send(String destination, String subject, String text) throws Exception;
}