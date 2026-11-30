package com.campusdual.cd2026mnd1g1.ws.controller;

import com.campusdual.cd2026mnd1g1.api.event.StockUpdatedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class StockEventController {
    private static final System.Logger LOGGER = System.getLogger(StockEventController.class.getName());
    private final CopyOnWriteArrayList<SseEmitter> subscribers = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        subscribers.add(emitter);
        emitter.onCompletion(() -> subscribers.remove(emitter));
        emitter.onTimeout(() -> subscribers.remove(emitter));
        emitter.onError(error -> subscribers.remove(emitter));
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(StockUpdatedEvent event) {
        for (SseEmitter subscriber : subscribers) {
            try {
                subscriber.send(SseEmitter.event()
                        .name("stock-updated")
                        .data(event.productId()));
            } catch (IOException | IllegalStateException exception) {
                subscribers.remove(subscriber);
                LOGGER.log(System.Logger.Level.WARNING, "No se pudo enviar el evento de stock al suscriptor.", exception);
            }
        }
    }
}
