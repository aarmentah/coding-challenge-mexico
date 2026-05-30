package com.synapsesai.whatsapp.approval.mapper;

import org.springframework.stereotype.Component;

import com.synapsesai.whatsapp.approval.model.ApprovalRequest;
import com.synapsesai.whatsapp.approval.properties.ApprovalProperties;

import lombok.RequiredArgsConstructor;

/**
 * Builds WhatsApp approval notification messages.
 */
@Component
@RequiredArgsConstructor
public class ApprovalMessageMapper {

    private final ApprovalProperties approvalProperties;

    /**
     * Formats the approval request as a WhatsApp text message.
     */
    public String buildApprovalMessage(ApprovalRequest request) {
        var opportunity = request.getOpportunity();

        return """
                🚨 Oportunidad de Arbitraje BTC

                ID: %s

                Comprar: %s %s
                Precio compra: $%s

                Vender: %s %s
                Precio venta: $%s

                Volumen: %s BTC
                Ganancia neta estimada: $%s
                Fees: $%s

                Responde:
                SI %s
                NO %s

                Expira en %d minutos.
                """.formatted(
                opportunity.id(),
                opportunity.buyExchange(),
                opportunity.buySymbol(),
                opportunity.buyPrice(),
                opportunity.sellExchange(),
                opportunity.sellSymbol(),
                opportunity.sellPrice(),
                opportunity.volume(),
                opportunity.netProfit(),
                opportunity.totalFees(),
                opportunity.id(),
                opportunity.id(),
                approvalProperties.getExpirationMinutes());
    }
}
