package com.sebas.globalest.assistant.domain.model;

import com.sebas.globalest.tour.domain.model.SearchTextNormalizer;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourStop;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Qué es: las reglas que deciden si hace falta la IA.
 *
 * <p>Para qué sirve: «tours en Barcelona» lo resuelve el buscador, gratis y al momento. «Algo tranquilo y
 * con historia», no.
 *
 * <p>Por dentro: una frase es simple si tiene de una a tres palabras con significado, sin cifras ni
 * negaciones. Con «sin multitudes» el buscador ignoraría el «sin» y daría justo lo contrario.
 */
public final class RoutingRules {

    private static final int MAX_WORDS = 3;
    private static final Pattern NOT_A_LETTER = Pattern.compile("[^\\p{L}]+");
    private static final Pattern DIGIT = Pattern.compile("\\p{Nd}");
    private static final Pattern ENGLISH_NOT = Pattern.compile("(?:n['’]t|\\b(?:dont|doesnt|didnt|isnt|wont|cant))\\b");

    // Todas las palabras van sin tildes y en minúsculas, como las deja SearchTextNormalizer.
    private static final Set<String> NEGATIONS = words("""
            sin no nada ni nunca evitar evitando evita menos excepto salvo apenas tampoco ningun ninguna poco poca pocos pocas
            sense res mai menys evitant cap tampoc gaire pocs poques
            without not never avoid avoiding except hardly few less neither nor
            senza non niente mai evitare evitando meno nessun nessuna nessuno poco poca pochi poche tranne
            ohne nicht kein keine keinen keiner keinem nie wenig wenige weniger kaum""");

    private static final Set<String> EMPTY_WORDS = words("""
            tour tours ruta rutas paseo paseos visita visitas excursion excursiones plan planes busco quiero
            un una unos unas el la los las de del en por para con y o a al algo algun alguna que me
            rutes passeig passejada excursio vull busco els les amb per i d l una
            route routes walk walks trip trips visit i want a an the of in at to for with and or some
            giro giri passeggiata gita voglio cerco il lo gli le di da con su e nel nella
            fuhrung fuhrungen rundgang spaziergang reise ich will suche ein eine der die das in im von mit und""");

    private RoutingRules() {
    }

    private static Set<String> words(String text) {
        return Arrays.stream(text.split("\\s+")).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Las palabras para el buscador, o vacío si la frase no es simple.
     */
    public static Optional<String> searchTerms(TravelerWish wish) {
        String text = SearchTextNormalizer.normalize(wish.text());
        if (DIGIT.matcher(text).find() || ENGLISH_NOT.matcher(text).find()) {
            return Optional.empty();
        }
        List<String> all = split(text).toList();
        if (all.stream().anyMatch(NEGATIONS::contains)) {
            return Optional.empty();
        }
        List<String> terms = all.stream().filter(word -> !EMPTY_WORDS.contains(word)).toList();
        return terms.isEmpty() || terms.size() > MAX_WORDS ? Optional.empty() : Optional.of(String.join(" ", terms));
    }

    /**
     * Comprueba que el tour contiene esas palabras enteras. El buscador se conforma con un trozo y encuentra
     * «mar» dentro de «Marrakech».
     */
    public static boolean mentions(Tour tour, String terms) {
        Stream<String> texts = Stream.of(
                Stream.of(tour.getName(), tour.getDescription()),
                tour.getCategories().stream(),
                tour.getStops().stream().map(TourStop::name)
        ).flatMap(part -> part);
        Set<String> tourWords = texts
                .flatMap(text -> split(SearchTextNormalizer.normalize(text)))
                .collect(Collectors.toSet());
        return split(terms).allMatch(tourWords::contains);
    }

    private static Stream<String> split(String text) {
        return NOT_A_LETTER.splitAsStream(text).filter(word -> !word.isEmpty());
    }
}
