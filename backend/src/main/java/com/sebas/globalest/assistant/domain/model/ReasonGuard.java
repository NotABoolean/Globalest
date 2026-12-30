package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.SearchTextNormalizer;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Qué es: el guardarraíl de los textos que acompañan a un tour: el motivo y la cita.
 *
 * <p>Para qué sirve: un motivo no se puede comprobar como una cita. Si habla de cifras, dinero, ofertas o
 * enlaces, no se enseña, porque sería justo lo que buscaría un guía tramposo.
 *
 * <p>Por dentro: con el motivo es estricto a propósito y borra alguno bueno, como «tiene 3 paradas». La cita la
 * escribió el guía y está comprobada, así que puede llevar cifras, pero no anunciar ofertas.
 */
public final class ReasonGuard {

    public static final int MAX_LENGTH = 300;

    // Sobre texto ya en minúsculas y sin tildes.
    private static final Pattern OFFER = Pattern.compile(
            "[\\p{Sc}%]|https?:|www\\."
                    + "|\\b(?:gratis|gratuit\\w*|descuent\\w*|ofert\\w*|descompt\\w*|discount\\w*|free of charge|for free"
                    + "|scont\\w*|rabatt\\w*|kostenlos\\w*|euros?|dolar\\w*|dollars?"
                    + "|por ciento|per cent|percent|per cento|prozent)\\b"
    );

    private static final Pattern DIGIT = Pattern.compile("\\p{Nd}");

    private ReasonGuard() {
    }

    public static Optional<String> clean(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        return isOffer(reason) || DIGIT.matcher(reason).find()
                ? Optional.empty()
                : Optional.of(reason.strip());
    }

    /**
     * Dice si un texto habla de dinero, de rebajas o manda a otra web.
     */
    public static boolean isOffer(String text) {
        return OFFER.matcher(SearchTextNormalizer.normalize(text)).find();
    }
}
