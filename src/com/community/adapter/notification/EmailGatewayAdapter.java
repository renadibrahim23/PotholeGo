package com.community.adapter.notification;

import com.community.adapter.notification.vendor.SmtpMailClient;
import com.community.model.user.User;
import com.community.strategy.notification.DeliveryResult;

public class EmailGatewayAdapter implements MessageGateway {
    private static final String FROM = "no-reply@potholego.org";

    private final SmtpMailClient client;

    public EmailGatewayAdapter(SmtpMailClient client) {
        this.client = client;
    }

    @Override
    public DeliveryResult deliver(User to, String message) {
        SmtpMailClient.Receipt receipt = client.sendMail(FROM, to.getEmail(), "Pothole Go notification", message);
        return receipt.accepted()
                ? new DeliveryResult(true, receipt.messageId(), "Email accepted (" + receipt.via() + ")")
                : new DeliveryResult(false, null, receipt.error());
    }
}
