package com.community.strategy.notification;

import com.community.adapter.notification.SmsGatewayAdapter;
import com.community.adapter.notification.MessageGateway;
import com.community.adapter.notification.vendor.SmsProviderClient;
import com.community.model.user.User;

// simulated: the real work is done by a gateway adapter around a (fake) provider SDK
public class SMSStrategy implements NotificationStrategy {
    private final MessageGateway gateway;

    public SMSStrategy() {
        this(new SmsGatewayAdapter(new SmsProviderClient()));
    }

    public SMSStrategy(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public DeliveryResult send(User to, String msg) {
        return gateway.deliver(to, msg);
    }
}
