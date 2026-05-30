package com.synapsesai.marketdata.coinbase.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Data;

/**
 * Subscription event block inside a subscriptions acknowledgement.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoinbaseSubscriptionEvent {

    private String type;
    private List<CoinbaseSubscriptionDetail> subscriptions;
}
