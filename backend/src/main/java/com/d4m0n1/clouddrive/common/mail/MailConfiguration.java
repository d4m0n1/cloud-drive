package com.d4m0n1.clouddrive.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
class MailConfiguration {

    private static final Logger log = LoggerFactory.getLogger(MailConfiguration.class);

    @Bean
    @ConditionalOnProperty(prefix = "spring.mail", name = "host")
    MailClient smtpMailClient(JavaMailSender mailSender) {
        return (to, subject, textBody) -> {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(to);
            message.setSubject(subject);
            message.setText(textBody);
            mailSender.send(message);
        };
    }

    @Bean
    @ConditionalOnMissingBean(MailClient.class)
    MailClient noOpMailClient() {
        return (to, subject, textBody) -> log.warn("Mail host is not configured; skipped email to {}", to);
    }
}
