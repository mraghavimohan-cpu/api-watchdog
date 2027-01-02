package com.watchdog.service;

import com.watchdog.model.AlertChannel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailSender implements AlertSender {

    private final ObjectProvider<JavaMailSender> mail;
    private final String from;

    public EmailSender(ObjectProvider<JavaMailSender> mail,
                       @Value("${spring.mail.username:}") String from) {
        this.mail = mail;
        this.from = from;
    }

    @Override
    public AlertChannel.Type type() {
        return AlertChannel.Type.EMAIL;
    }

    @Override
    public void send(String to, String subject, String text) {
        // Spring only creates a JavaMailSender when SPRING_MAIL_HOST is set.
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("Email is not configured on the server (set SPRING_MAIL_HOST and the other SPRING_MAIL_* variables)");
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        if (!from.isBlank()) msg.setFrom(from);
        msg.setTo(to);
        msg.setSubject(subject);
        msg.setText(text);
        sender.send(msg);
    }
}