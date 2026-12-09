package org.sasanlabs.benchmark.service;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.type.LogicalType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.SastGroundTruthEntry;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.internal.utility.Variant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/** Reads standalone or facade ground truth without changing the scanner-facing endpoints. */
@Service
public class BenchmarkGroundTruthProvider {
    private static final Logger LOGGER = LogManager.getLogger(BenchmarkGroundTruthProvider.class);
    private static final String JSON_ARRAY_PREFIX = "[";
    private static final String JSON_OBJECT_PREFIX = "{";

    private final RestTemplate restTemplate;
    private final IExpectedIssuesProvider localIssues;
    private final ObjectMapper objectMapper;
    private final String dastUrl;
    private final String localDastUrl;
    private final String sastUrl;
    private final String applicationName;

    public BenchmarkGroundTruthProvider(
            RestTemplate restTemplate,
            IExpectedIssuesProvider localIssues,
            ObjectMapper objectMapper,
            @Value("${benchmark.dast.ground-truth.url}") String dastUrl,
            @Value(
                            "${benchmark.dast.ground-truth.fallback-url:http://localhost:${server.port:9090}${server.servlet.context-path:/VulnerableApp}/scanner/dast}")
                    String localDastUrl,
            @Value("${benchmark.sast.ground-truth.url:}") String sastUrl,
            @Value("${benchmark.application-name:VulnerableApp}") String applicationName) {
        this.restTemplate = restTemplate;
        this.localIssues = localIssues;
        this.objectMapper = strictMapper(objectMapper);
        this.dastUrl = dastUrl;
        this.localDastUrl = localDastUrl;
        this.sastUrl = sastUrl;
        this.applicationName = applicationName;
    }

    private static ObjectMapper strictMapper(ObjectMapper base) {
        ObjectMapper mapper = base.copy();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS, true);
        mapper.configure(DeserializationFeature.ACCEPT_FLOAT_AS_INT, false);
        mapper.configure(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, true);
        mapper.coercionConfigFor(LogicalType.Integer)
                .setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
        mapper.coercionConfigFor(LogicalType.Textual)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
        mapper.coercionConfigFor(LogicalType.Enum)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail);
        SimpleModule strictEnums = new SimpleModule();
        strictEnums.addDeserializer(Variant.class, exactEnumDeserializer(Variant.class));
        strictEnums.addDeserializer(Protocol.class, exactEnumDeserializer(Protocol.class));
        mapper.registerModule(strictEnums);
        return mapper;
    }

    private static <E extends Enum<E>> JsonDeserializer<E> exactEnumDeserializer(
            Class<E> enumType) {
        return new JsonDeserializer<>() {
            @Override
            public E deserialize(JsonParser parser, DeserializationContext context)
                    throws IOException {
                if (parser.currentToken() != JsonToken.VALUE_STRING) {
                    return context.reportInputMismatch(
                            enumType,
                            "Expected exact enum string for %s",
                            enumType.getSimpleName());
                }
                String raw = parser.getText();
                try {
                    return Enum.valueOf(enumType, raw);
                } catch (IllegalArgumentException unknown) {
                    throw context.weirdStringException(raw, enumType, "Invalid enum value");
                }
            }
        };
    }

    GroundTruth<DastGroundTruthEntry> loadDast() throws IOException {
        if (dastUrl == null || dastUrl.isBlank()) {
            return fetch(
                    localDastUrl,
                    ScanType.DAST,
                    true,
                    DastGroundTruthEntry.class,
                    BenchmarkGroundTruthProvider::validateDastRows);
        }
        try {
            return fetch(
                    dastUrl,
                    ScanType.DAST,
                    false,
                    DastGroundTruthEntry.class,
                    BenchmarkGroundTruthProvider::validateDastRows);
        } catch (IOException failure) {
            logFallback(ScanType.DAST, dastUrl, failure);
            if (dastUrl.equals(localDastUrl)) {
                throw failure;
            }
            return fetch(
                    localDastUrl,
                    ScanType.DAST,
                    true,
                    DastGroundTruthEntry.class,
                    BenchmarkGroundTruthProvider::validateDastRows);
        }
    }

    /** SAST rows stay {@link ExpectedIssue}s so their {@code lineCount} reaches the matcher. */
    GroundTruth<ExpectedIssue> loadSast() throws IOException {
        if (sastUrl == null || sastUrl.isBlank()) {
            return localSast(false);
        }
        try {
            return fetch(
                    sastUrl,
                    ScanType.SAST,
                    false,
                    SastGroundTruthEntry.class,
                    BenchmarkGroundTruthProvider::toExpectedIssues);
        } catch (IOException failure) {
            logFallback(ScanType.SAST, sastUrl, failure);
            return localSast(true);
        }
    }

    private static void logFallback(ScanType type, String url, IOException failure) {
        LOGGER.warn(
                "Unable to load {} ground truth from {}; using local ground truth",
                type,
                url,
                failure);
    }

    private GroundTruth<ExpectedIssue> localSast(boolean fallback) throws IOException {
        return new GroundTruth<>(
                Collections.singletonMap(applicationName, localIssues.getExpectedIssues()),
                fallback,
                applicationName);
    }

    private <D, T> GroundTruth<T> fetch(
            String url,
            ScanType type,
            boolean fallback,
            Class<D> dtoClass,
            RowConverter<D, T> converter)
            throws IOException {
        final String rawBody;
        try {
            rawBody = restTemplate.getForObject(url, String.class);
        } catch (RuntimeException failure) {
            // A bad URL, header or redirect can throw more than RestClientException.
            throw new IOException("Failed to fetch " + type + " ground truth from " + url, failure);
        }
        String trimmed = rawBody == null ? "" : rawBody.trim();
        JavaType listType =
                objectMapper.getTypeFactory().constructCollectionType(List.class, dtoClass);
        Map<String, List<T>> apps = new LinkedHashMap<>();
        boolean standaloneArray;
        if (trimmed.startsWith(JSON_ARRAY_PREFIX)) {
            standaloneArray = true;
            List<D> entries = objectMapper.readValue(trimmed, listType);
            apps.put(applicationName, converter.convert(entries));
        } else if (trimmed.startsWith(JSON_OBJECT_PREFIX)) {
            standaloneArray = false;
            JavaType keyType = objectMapper.getTypeFactory().constructType(String.class);
            JavaType mapType =
                    objectMapper
                            .getTypeFactory()
                            .constructMapType(LinkedHashMap.class, keyType, listType);
            Map<String, List<D>> decoded = objectMapper.readValue(trimmed, mapType);
            for (Map.Entry<String, List<D>> app : decoded.entrySet()) {
                if (app.getKey() == null || app.getKey().isBlank()) {
                    throw new IOException("Ground truth application name is empty");
                }
                if (app.getValue() == null) {
                    throw new IOException("Ground truth for each application must be an array");
                }
                apps.put(app.getKey(), converter.convert(app.getValue()));
            }
        } else {
            throw new IOException(
                    "Expected an array or application-keyed ground truth object from " + url);
        }
        if (apps.isEmpty()) {
            throw new IOException(
                    "Facade returned no applications; local ground truth is required");
        }
        return new GroundTruth<>(apps, fallback, standaloneArray ? applicationName : null);
    }

    private interface RowConverter<D, T> {
        List<T> convert(List<D> entries) throws IOException;
    }

    /**
     * A missing or null {@code lineCount} is 1, as for a CSV row without one. {@code
     * numberOfSources} is not used for scoring and is 0 when omitted.
     */
    private static List<ExpectedIssue> toExpectedIssues(List<SastGroundTruthEntry> entries)
            throws IOException {
        List<ExpectedIssue> rows = new ArrayList<>();
        for (SastGroundTruthEntry entry : entries) {
            if (entry == null) {
                throw new IOException("Ground truth row must be an object");
            }
            if (entry.getFilePath() == null
                    || entry.getFilePath().isBlank()
                    || entry.getLine() == null
                    || entry.getLine() < 1) {
                throw new IOException(
                        "SAST ground truth requires a nonblank filePath and a positive line");
            }
            String label = entry.getType();
            String cwe = entry.getCwe();
            if ((label == null || label.isBlank()) && (cwe == null || cwe.isBlank())) {
                throw new IOException("SAST ground truth requires type or cwe");
            }
            int lineCount = 1;
            if (entry.getLineCount() != null) {
                if (entry.getLineCount() < 1) {
                    throw new IOException(
                            "SAST ground truth lineCount must be an integer from 1 to "
                                    + Integer.MAX_VALUE);
                }
                lineCount = entry.getLineCount();
            }
            int numberOfSources =
                    entry.getNumberOfSources() == null ? 0 : entry.getNumberOfSources();
            rows.add(
                    new ExpectedIssue(
                            cwe,
                            label,
                            entry.getFilePath(),
                            entry.getLine(),
                            numberOfSources,
                            lineCount));
        }
        return rows;
    }

    private static List<DastGroundTruthEntry> validateDastRows(List<DastGroundTruthEntry> entries)
            throws IOException {
        List<DastGroundTruthEntry> validated = new ArrayList<>(entries.size());
        for (DastGroundTruthEntry entry : entries) {
            if (entry == null) {
                throw new IOException("Ground truth row must be an object");
            }
            if (entry.getUrl() == null || entry.getUrl().isBlank()) {
                throw new IOException("DAST ground truth requires a nonempty url");
            }
            if (entry.getVariant() == null) {
                throw new IOException("DAST ground truth requires a SECURE or UNSECURE variant");
            }
            if (entry.getVariant() == Variant.UNSECURE) {
                List<String> types = entry.getVulnerabilityTypes();
                if (types == null || types.isEmpty()) {
                    throw new IOException(
                            "UNSECURE DAST ground truth requires a url and at least one type");
                }
                for (String label : types) {
                    if (label == null || label.isBlank()) {
                        throw new IOException("DAST vulnerability type must be a nonempty string");
                    }
                }
            }
            validateIds(entry.getCweIds(), DastGroundTruthEntry.FIELD_CWE_IDS);
            validateIds(entry.getWascIds(), DastGroundTruthEntry.FIELD_WASC_IDS);
            validated.add(entry);
        }
        return validated;
    }

    private static void validateIds(List<Integer> ids, String fieldName) throws IOException {
        if (ids == null) {
            return;
        }
        for (Integer id : ids) {
            if (id == null) {
                throw new IOException("DAST ground truth " + fieldName + " cannot contain null");
            }
        }
    }

    static class GroundTruth<T> {
        final Map<String, List<T>> applications;
        final boolean fallback;
        final String standaloneApplication;

        GroundTruth(
                Map<String, List<T>> applications, boolean fallback, String standaloneApplication) {
            this.applications = applications;
            this.fallback = fallback;
            this.standaloneApplication = standaloneApplication;
        }
    }
}
