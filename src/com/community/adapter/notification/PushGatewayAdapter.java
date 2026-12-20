package com.community.adapter.notification;

import java.util.Map;

import com.community.adapter.notification.vendor.PushServiceClient;
import com.community.model.user.User;
import com.community.strategy.notification.DeliveryResult;

public class PushGatewayAdapter implements MessageGateway {
    private final PushServiceClient client;

    public PushGatewayAdapter(PushServiceClient client) {
        this.client = client;
    }

    @Override
    public DeliveryResult deliver(User to, String message) {
        PushServiceClient.Ack ack = client.pushToDevice("device-" + to.getId(), "Pothole Go", Map.of("body", message));
        return ack.delivered()
                ? new DeliveryResult(true, ack.id(), "Push delivered")
                : new DeliveryResult(false, null, ack.error());
    }
}
