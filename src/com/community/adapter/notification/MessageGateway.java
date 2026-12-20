package com.community.adapter.notification;

import com.community.model.user.User;
import com.community.strategy.notification.DeliveryResult;

// Adapter pattern, target interface: what the notification strategies talk to.
// Each provider SDK (mail, SMS, push) is wrapped by an adapter that implements this.
public interface MessageGateway {
    DeliveryResult deliver(User to, String message);
}
