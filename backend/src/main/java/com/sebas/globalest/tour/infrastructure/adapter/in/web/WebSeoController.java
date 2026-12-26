package com.sebas.globalest.tour.infrastructure.adapter.in.web;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.TourSearchFilter;
import com.sebas.globalest.tour.domain.model.TourStop;
import com.sebas.globalest.tour.domain.port.in.FindToursByRegionUseCase;
import com.sebas.globalest.tour.domain.port.in.GetTourDetailUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Qué es: los endpoints públicos de SEO web ({@code /robots.txt}, {@code /sitemap.xml} y
 * {@code /share/tour/{id}}).
 *
 * <p>Para qué sirve: permite que buscadores y previsualizaciones sociales (WhatsApp, X, Telegram,
 * LinkedIn) lean el título, la foto, el precio y Schema.org {@code TouristTrip} de cada tour aunque
 * la aplicación principal sea una SPA de Expo Web.
 *
 * <p>Por dentro: lee tours usando {@link GetTourDetailUseCase#getPublicTour(UUID)} para no crear
 * claves de invitado en Redis cuando un bot rastrea la web.
 */
@RestController
public class WebSeoController {

    private final GetTourDetailUseCase getTourDetailUseCase;
    private final FindToursByRegionUseCase findToursByRegionUseCase;
    private final JsonMapper jsonMapper;
    private final String publicWebUrl;

    public WebSeoController(
            GetTourDetailUseCase getTourDetailUseCase,
            FindToursByRegionUseCase findToursByRegionUseCase,
            JsonMapper jsonMapper,
            @Value("${globalest.web.public-url:http://localhost:8081}") String publicWebUrl
    ) {
        this.getTourDetailUseCase = getTourDetailUseCase;
        this.findToursByRegionUseCase = findToursByRegionUseCase;
        this.jsonMapper = jsonMapper;
        this.publicWebUrl = publicWebUrl == null ? "" : publicWebUrl.strip().replaceAll("/+$", "");
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public String robotsTxt() {
        return """
                User-agent: *
                Allow: /
                Allow: /tour/
                Disallow: /api/
                Disallow: /cuenta
                Disallow: /reservas
                Disallow: /publicar
                Sitemap: %s/sitemap.xml
                """.formatted(publicWebUrl);
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public String sitemapXml() {
        List<Tour> tours = findToursByRegionUseCase.searchGlobal(TourSearchFilter.empty(), 100);
        var xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        appendUrl(xml, publicWebUrl + "/", null);
        for (Tour tour : tours) {
            String lastMod = tour.getUpdatedAt() == null ? null : tour.getUpdatedAt().toString();
            appendUrl(xml, publicWebUrl + "/tour/" + tour.getId(), lastMod);
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    @GetMapping(value = "/share/tour/{id}", produces = "text/html; charset=UTF-8")
    public ResponseEntity<String> shareTour(@PathVariable UUID id) {
        Tour tour = getTourDetailUseCase.getPublicTour(id);
        String canonicalUrl = publicWebUrl + "/tour/" + tour.getId();
        String title = tour.getName() + " — Globalest";
        String description = summarize(tour.getDescription());
        String cover = tour.getImageUrls().isEmpty() ? null : tour.getImageUrls().getFirst();
        String jsonLd = buildTouristTripJsonLd(tour, canonicalUrl, cover);

        var html = new StringBuilder();
        html.append("<!doctype html>\n<html lang=\"es\">\n<head>\n");
        html.append("<meta charset=\"utf-8\">\n");
        html.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        html.append("<title>").append(escapeHtml(title)).append("</title>\n");
        html.append("<meta name=\"description\" content=\"").append(escapeHtml(description)).append("\">\n");
        html.append("<link rel=\"canonical\" href=\"").append(escapeHtml(canonicalUrl)).append("\">\n");
        html.append("<meta property=\"og:type\" content=\"website\">\n");
        html.append("<meta property=\"og:site_name\" content=\"Globalest\">\n");
        html.append("<meta property=\"og:title\" content=\"").append(escapeHtml(title)).append("\">\n");
        html.append("<meta property=\"og:description\" content=\"").append(escapeHtml(description)).append("\">\n");
        html.append("<meta property=\"og:url\" content=\"").append(escapeHtml(canonicalUrl)).append("\">\n");
        if (cover != null && isSafeHttpUrl(cover)) {
            html.append("<meta property=\"og:image\" content=\"").append(escapeHtml(cover)).append("\">\n");
            html.append("<meta name=\"twitter:card\" content=\"summary_large_image\">\n");
            html.append("<meta name=\"twitter:image\" content=\"").append(escapeHtml(cover)).append("\">\n");
        } else {
            html.append("<meta name=\"twitter:card\" content=\"summary\">\n");
        }
        html.append("<meta name=\"twitter:title\" content=\"").append(escapeHtml(title)).append("\">\n");
        html.append("<meta name=\"twitter:description\" content=\"").append(escapeHtml(description)).append("\">\n");
        html.append("<script type=\"application/ld+json\">").append(jsonLd).append("</script>\n");
        html.append("</head>\n<body>\n");
        html.append("<main><h1>").append(escapeHtml(tour.getName())).append("</h1>");
        html.append("<p>").append(escapeHtml(description)).append("</p>");
        html.append("<p><a href=\"").append(escapeHtml(canonicalUrl)).append("\">Abrir tour en Globalest</a></p></main>\n");
        html.append("</body>\n</html>\n");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html; charset=UTF-8"))
                .body(html.toString());
    }

    private String buildTouristTripJsonLd(Tour tour, String canonicalUrl, String cover) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@context", "https://schema.org");
        data.put("@type", "TouristTrip");
        data.put("name", tour.getName());
        data.put("description", summarize(tour.getDescription()));
        data.put("url", canonicalUrl);
        if (cover != null && isSafeHttpUrl(cover)) {
            data.put("image", List.of(cover));
        }
        Map<String, Object> offer = new LinkedHashMap<>();
        offer.put("@type", "Offer");
        offer.put("price", tour.getPrice());
        offer.put("priceCurrency", "EUR");
        offer.put("url", canonicalUrl);
        data.put("offers", offer);

        if (!tour.getStops().isEmpty()) {
            List<Map<String, Object>> stops = tour.getStops().stream()
                    .map(this::stopToSchema)
                    .toList();
            data.put("itinerary", Map.of("@type", "ItemList", "itemListElement", stops));
        }
        // Escapa "<" para impedir que una descripción con "</script>" cierre la etiqueta JSON-LD.
        return jsonMapper.writeValueAsString(data).replace("<", "\\u003c");
    }

    private Map<String, Object> stopToSchema(TourStop stop) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("@type", "Place");
        item.put("name", stop.name());
        if (stop.description() != null && !stop.description().isBlank()) {
            item.put("description", stop.description());
        }
        return item;
    }

    private static void appendUrl(StringBuilder xml, String loc, String lastMod) {
        xml.append("  <url><loc>").append(escapeXml(loc)).append("</loc>");
        if (lastMod != null) {
            xml.append("<lastmod>").append(escapeXml(lastMod)).append("</lastmod>");
        }
        xml.append("</url>\n");
    }

    private static String summarize(String text) {
        if (text == null || text.isBlank()) {
            return "Descubre y reserva tours locales en Globalest.";
        }
        String singleLine = text.strip().replaceAll("\\s+", " ");
        return singleLine.length() <= 160 ? singleLine : singleLine.substring(0, 157) + "...";
    }

    private static boolean isSafeHttpUrl(String url) {
        return url.startsWith("https://") || url.startsWith("http://");
    }

    private static String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escapeXml(String value) {
        return escapeHtml(value).replace("&#39;", "&apos;");
    }
}
