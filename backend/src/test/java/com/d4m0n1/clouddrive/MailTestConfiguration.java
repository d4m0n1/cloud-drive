package com.d4m0n1.clouddrive;

import com.d4m0n1.clouddrive.common.mail.MailClient;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class MailTestConfiguration {

    @Bean
    @Primary
    RecordingMailClient mailClient() {
        return new RecordingMailClient();
    }

    public static final class RecordingMailClient implements MailClient {

        private final List<SentMail> messages = new ArrayList<>();

        @Override
        public synchronized void send(String to, String subject, String textBody) {
            messages.add(new SentMail(to, subject, textBody));
        }

        public synchronized void clear() {
            messages.clear();
        }

        public synchronized SentMail lastMessage() {
            if (messages.isEmpty()) {
                throw new IllegalStateException("No mail was sent");
            }
            return messages.getLast();
        }

        public synchronized int size() {
            return messages.size();
        }
    }

    public record SentMail(String to, String subject, String textBody) {
    }
}
