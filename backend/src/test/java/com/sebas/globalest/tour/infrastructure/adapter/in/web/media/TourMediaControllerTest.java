package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

import com.sebas.globalest.media.application.service.PhotoService;
import com.sebas.globalest.media.infrastructure.adapter.out.storage.LocalDiskMediaStorageAdapter;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.shared.infrastructure.security.JwtCodecConfig;
import com.sebas.globalest.shared.infrastructure.security.JwtProperties;
import com.sebas.globalest.shared.infrastructure.security.SecurityConfig;
import com.sebas.globalest.shared.infrastructure.web.ProblemDetailExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TourMediaController.class)
@Import({SecurityConfig.class, JwtCodecConfig.class, ProblemDetailExceptionHandler.class,
        PhotoService.class, LocalDiskMediaStorageAdapter.class})
class TourMediaControllerTest {

    @TempDir
    static Path tempUploadDir;

    @DynamicPropertySource
    static void overrideUploadDir(DynamicPropertyRegistry registry) {
        registry.add("globalest.media.upload-dir", () -> tempUploadDir.toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    @DisplayName("POST /api/v1/media/tours sin JWT debe devolver 401 UNAUTHORIZED")
    void shouldReturn401WhenUploadingWithoutJwt() throws Exception {
        var file = new MockMultipartFile("file", "photo.png", "image/png", createPngBytes());

        mockMvc.perform(multipart("/api/v1/media/tours").file(file))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /api/v1/media/tours con JWT debe sanear el PNG, descartar el nombre original y servirlo con cabeceras seguras")
    void shouldSanitizeUploadedPngDiscardOriginalNameAndServeWithSecurityHeaders() throws Exception {
        byte[] validPng = createPngBytes();
        byte[] trojanTail = "MZ-TROJAN-PAYLOAD-<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        byte[] polyglot = new byte[validPng.length + trojanTail.length];
        System.arraycopy(validPng, 0, polyglot, 0, validPng.length);
        System.arraycopy(trojanTail, 0, polyglot, validPng.length, trojanTail.length);

        var file = new MockMultipartFile("file", "../../trojan.png.exe", "image/png", polyglot);

        MvcResult uploadResult = mockMvc.perform(multipart("/api/v1/media/tours")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.width").value(8))
                .andExpect(jsonPath("$.height").value(8))
                .andReturn();

        JsonNode json = jsonMapper.readTree(uploadResult.getResponse().getContentAsString());
        String storedFilename = json.get("filename").asString();
        assertThat(storedFilename).matches("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png$");
        assertThat(storedFilename).doesNotContain("trojan").doesNotContain(".exe");

        MvcResult getResult = mockMvc.perform(get("/api/v1/media/tours/{filename}", storedFilename))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable"))
                .andReturn();

        String servedAscii = new String(getResult.getResponse().getContentAsByteArray(), StandardCharsets.ISO_8859_1);
        assertThat(servedAscii)
                .doesNotContain("MZ-TROJAN")
                .doesNotContain("<script>");
    }

    @Test
    @DisplayName("POST /api/v1/media/tours con ejecutable .exe renombrado a .png debe devolver 400 INVALID_IMAGE")
    void shouldRejectDisguisedExecutableWith400ProblemDetail() throws Exception {
        byte[] exeBytes = new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        var disguised = new MockMultipartFile("file", "innocent.png", "image/png", exeBytes);

        mockMvc.perform(multipart("/api/v1/media/tours")
                        .file(disguised)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("INVALID_IMAGE"));
    }

    @Test
    @DisplayName("GET /api/v1/media/tours con nombres no UUID o traversal debe rechazar la petición (404 / 4xx)")
    void shouldReturn404ForInvalidOrTraversalFilenames() throws Exception {
        mockMvc.perform(get("/api/v1/media/tours/evil.html"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/media/tours/0193c8a0-0000-7000-8000-000000000001.exe"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(URI.create("/api/v1/media/tours/..%2Fpom.xml")))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("GET con size=mini devuelve la copia pequeña y, si no existe, la original")
    void shouldServeReducedCopyAndFallBackToOriginal() throws Exception {
        var file = new MockMultipartFile("file", "foto.png", "image/png", createPngBytes());
        MvcResult upload = mockMvc.perform(multipart("/api/v1/media/tours")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + encodeJwt(UuidV7.generate())))
                .andExpect(status().isCreated())
                .andReturn();
        String filename = jsonMapper.readTree(upload.getResponse().getContentAsString()).get("filename").asString();

        mockMvc.perform(get("/api/v1/media/tours/{filename}", filename).param("size", "mini"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "public, max-age=31536000, immutable"));

        // La foto mide 8 px: no hay copia media, así que llega la original en PNG.
        mockMvc.perform(get("/api/v1/media/tours/{filename}", filename).param("size", "media"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/api/v1/media/tours/0193c8a0-0000-7000-8000-000000000001.jpg").param("size", "mini"))
                .andExpect(status().isNotFound());
    }

    private static byte[] createPngBytes() throws Exception {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 8, 8);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private String encodeJwt(UUID userId) {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(15)))
                .id(UuidV7.generate().toString())
                .claim("email", "media@globalest.com")
                .claim("username", "media_tester")
                .claim("role", "COMPANY")
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
