package com.synapsesai.whatsapp.approval.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * WhatsApp approval workflow configuration.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "approval")
public class ApprovalProperties {

    private int expirationMinutes = 5;
    private String authorizedPhone = "521XXXXXXXXXX";
    private String defaultLanguage = "es-MX";
}
