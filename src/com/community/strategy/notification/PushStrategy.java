package com.community.strategy.notification;

import com.community.adapter.notification.PushGatewayAdapter;
import com.community.adapter.notification.MessageGateway;
import com.community.adapter.notification.vendor.PushServiceClient;
import com.community.model.user.User;

// simulated: the real work is done by a gateway adapter around a (fake) provider SDK
public class PushStrategy implements NotificationStrategy {
    private final MessageGateway gateway;

    public PushStrategy() {
        this(new PushGatewayAdapter(new PushServiceClient()));
    }

    public PushStrategy(MessageGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public DeliveryResult send(User to, String msg) {
        return gateway.deliver(to, msg);
    }
}
