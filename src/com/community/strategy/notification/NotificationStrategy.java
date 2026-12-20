package com.community.strategy.notification;

import com.community.model.user.User;

public interface NotificationStrategy {
    DeliveryResult send(User to, String msg);
}
