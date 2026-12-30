package io.github.prana115.openseat.notify;

/** Throws if the message could not be handed over. */
public interface Mailer {
    void send(Outbox.Message message);
}
