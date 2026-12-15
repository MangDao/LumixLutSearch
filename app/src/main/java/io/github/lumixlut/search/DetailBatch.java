package io.github.lumixlut.search;

import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Runs on a worker. A failed row stays eligible for the next refresh. */
final class DetailBatch {
    interface Progress { void show(int index, int total); }

    final int saved;
    final int remaining;

    DetailBatch(int saved, int remaining) {
        this.saved = saved;
        this.remaining = remaining;
    }

    static DetailBatch run(Store store, List<String> codes, String lang, Api.Progress retry,
                           BooleanSupplier cancelled, Progress progress) {
        int saved = 0, consecutiveErrors = 0;
        for (int i = 0; i < codes.size(); i++) {
            if (cancelled.getAsBoolean() || !lang.equals(Api.lang())) break;
            String code = codes.get(i);
            if (i % 5 == 0) progress.show(i, codes.size());
            try {
                Lut detail = Api.detail(code, lang, retry);
                consecutiveErrors = 0;
                if (cancelled.getAsBoolean() || !lang.equals(Api.lang())) break;
                if (detail != null && code.equals(detail.code) && store.upsertDetail(detail, lang)) {
                    saved++;
                }
            } catch (IOException failure) {
                // Avoid spending the full retry budget on every row during an outage.
                if (Thread.currentThread().isInterrupted()) break;
                if (failure instanceof Api.ApiException && ((Api.ApiException) failure).fatal) {
                    int status = ((Api.ApiException) failure).code;
                    if (status == 429 || status == 401 || status == 403) break;
                    consecutiveErrors = 0; // e.g. a removed LUT should not block later rows
                } else if (++consecutiveErrors >= 3) {
                    break;
                }
            }
        }
        return new DetailBatch(saved, codes.size() - saved);
    }
}
