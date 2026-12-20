package com.community.adapter.notification;

import com.community.adapter.notification.vendor.SmsProviderClient;
import com.community.model.user.User;
import com.community.model.user.Volunteer;
import com.community.strategy.notification.DeliveryResult;

public class SmsGatewayAdapter implements MessageGateway {
    private static final String SENDER_ID = "PotholeGo";

    private final SmsProviderClient client;

    public SmsGatewayAdapter(SmsProviderClient client) {
        this.client = client;
    }

    @Override
    public DeliveryResult deliver(User to, String message) {
        SmsProviderClient.Reply reply = client.submitSms(SENDER_ID, numberOf(to), message);
        return "QUEUED".equals(reply.status())
                ? new DeliveryResult(true, reply.id(), "SMS queued")
                : new DeliveryResult(false, null, reply.reason());
    }

    // Only volunteers give a phone number. Everyone else gets a made-up number derived from
    // their id, so the simulated SMS channel still works for every user.
    private static String numberOf(User user) {
        if (user instanceof Volunteer v && v.getPhone() != null && !v.getPhone().isBlank()) {
            return v.getPhone();
        }
        return String.format("+2010000%05d", user.getId());
    }
}
