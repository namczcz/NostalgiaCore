package io.nostalgiacore.event;

/** A registered event handler; equivalent to a PHP callable passed to BaseEvent::register(). */
@FunctionalInterface
public interface EventCallable {
    void call(BaseEvent event);
}
