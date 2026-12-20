package com.community.strategy.notification;

import com.community.adapter.notification.EmailGatewayAdapter;
import com.community.adapter.notification.MessageGateway;
import com.community.adapter.notification.vendor.SmtpMailClient;
import com.community.model.user.User;

// simulated: the real work is done by a gateway adapter around a (fake) provider SDK
public class EmailStrategy implements NotificationStrategy {
    private final MessageGateway gateway;

    public EmailStrategy() {
        this(new EmailGatewayAdapter(new SmtpMailClient()));
    }

    public EmailStrategy(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public DeliveryResult send(User to, String msg) {
        return gateway.deliver(to, msg);
    }
}
