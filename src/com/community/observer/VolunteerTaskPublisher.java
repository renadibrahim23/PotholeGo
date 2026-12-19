package com.community.observer;

import java.util.ArrayList;
import java.util.List;


public class VolunteerTaskPublisher implements Publisher {
    private final List<Subscriber> subscribers = new ArrayList<>();

    @Override
    public void subscribe(Subscriber s) {
        subscribers.add(s);
    }

    @Override
    public void unsubscribe(Subscriber s) {
        subscribers.remove(s);
    }

    @Override
    public void notifySubscribers() {
        for (Subscriber s : new ArrayList<>(subscribers)) {
            s.update();
        }
    }
}
