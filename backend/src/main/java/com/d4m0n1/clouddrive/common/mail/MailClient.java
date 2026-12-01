package com.d4m0n1.clouddrive.common.mail;

public interface MailClient {

    void send(String to, String subject, String textBody);
}
