package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.SearchTextNormalizer;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Qué es: el guardarraíl de los motivos que redacta la IA.
 *
 * <p>Para qué sirve: un motivo no se puede comprobar como una cita. Si habla de cifras, dinero, ofertas o
 * enlaces, no se enseña, porque sería justo lo que buscaría un guía tramposo.
 *
 * <p>Por dentro: es estricto a propósito. También borra algún motivo bueno, como «tiene 3 paradas».
 */
public final class ReasonGuard {

    public static final int MAX_LENGTH = 300;

    // Sobre texto ya en minúsculas y sin tildes.
    private static final Pattern FORBIDDEN = Pattern.compile(
            "[\\p{Nd}\\p{Sc}%]|https?:|www\\."
                    + "|\\b(?:gratis|gratuit\\w*|descuent\\w*|ofert\\w*|descompt\\w*|discount\\w*|free of charge|for free"
                    + "|scont\\w*|rabatt\\w*|kostenlos\\w*|euros?|dolar\\w*|dollars?"
                    + "|por ciento|per cent|percent|per cento|prozent)\\b"
    );

    private ReasonGuard() {
    }

    public static Optional<String> clean(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        return FORBIDDEN.matcher(SearchTextNormalizer.normalize(reason)).find()
                ? Optional.empty()
                : Optional.of(reason.strip());
    }
}
