package com.example.chroner.http;

import com.example.chroner.services.WebhookService;

public final class WebhookApi {
    private WebhookApi() {
    }

    public static Router register(Router router, WebhookService service) {
        router.addPublic("POST", "/hooks/{id}", 202,
                (tenant, params, body, exchange) ->
                        service.trigger(
                                params.get("id"),
                                body,
                                exchange.getRequestHeaders().getFirst("X-Chroner-Signature")));
        return router;
    }
}
