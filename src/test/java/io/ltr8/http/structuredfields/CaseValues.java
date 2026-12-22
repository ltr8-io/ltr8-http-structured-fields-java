package io.ltr8.http.structuredfields;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A value of the hub's suite in this library's types and back: a case's {@code value} made with the public
 * constructors, as a caller makes one, and a value read stated in the suite's shape, so that a case's {@code accepted}
 * is compared whole.
 */
final class CaseValues {

    private CaseValues() {
    }

    /**
     * The value of {@code format} the suite states, made by the public constructors.
     *
     * @throws StructuredFieldValueException where a constructor refuses what the writer could not write
     */
    static Object make(String format, Object value) {
        return switch (format) {
            case "list" -> new SfList(((List<?>) value).stream().map(CaseValues::member).toList());
            case "dictionary" -> {
                LinkedHashMap<String, Member> members = new LinkedHashMap<>();
                for (Object entry : (List<?>) value) {
                    Map<?, ?> pair = (Map<?, ?>) entry;
                    members.put((String) pair.get("key"), member(pair.get("value")));
                }
                yield SfDictionary.of(members);
            }
            case "item" -> item(value);
            default -> throw new IllegalArgumentException("no format " + format);
        };
    }

    private static Member member(Object value) {
        Map<?, ?> member = (Map<?, ?>) value;
        if (member.containsKey("inner_list")) {
            return new InnerList(((List<?>) member.get("inner_list")).stream().map(CaseValues::item).toList(),
                    parameters(member.get("parameters")));
        }
        return item(value);
    }

    private static SfItem item(Object value) {
        Map<?, ?> item = (Map<?, ?>) value;
        return new SfItem(bareItem(item.get("bare_item")), parameters(item.get("parameters")));
    }

    private static Parameters parameters(Object value) {
        LinkedHashMap<String, BareItem> parameters = new LinkedHashMap<>();
        for (Object entry : (List<?>) value) {
            Map<?, ?> pair = (Map<?, ?>) entry;
            parameters.put((String) pair.get("key"), bareItem(pair.get("value")));
        }
        return Parameters.of(parameters);
    }

    static BareItem bareItem(Object value) {
        Map<?, ?> bare = (Map<?, ?>) value;
        if (bare.size() != 1) {
            throw new IllegalArgumentException("a bare item of " + bare.keySet());
        }
        Map.Entry<?, ?> only = bare.entrySet().iterator().next();
        Object v = only.getValue();
        return switch ((String) only.getKey()) {
            case "integer" -> new SfInteger(Long.parseLong((String) v));
            case "decimal" -> new SfDecimal(new BigDecimal((String) v));
            case "string" -> new SfString((String) v);
            case "token" -> new SfToken((String) v);
            case "byte_sequence" -> new SfByteSequence(HexFormat.of().parseHex((String) v));
            case "boolean" -> new SfBoolean((Boolean) v);
            case "date" -> SfDate.ofEpochSecond(Long.parseLong((String) v));
            case "display_string" -> new SfDisplayString((String) v);
            default -> throw new IllegalArgumentException("no bare item " + only.getKey());
        };
    }

    /** {@code value} in the suite's shape: each map's keys as the suite names them, and each text as itself. */
    static Object state(Object value) {
        return switch (value) {
            case SfList list -> list.members().stream().map(CaseValues::state).toList();
            case SfDictionary dictionary -> {
                List<Object> members = new ArrayList<>();
                for (int i = 0; i < dictionary.size(); i++) {
                    members.add(pair(dictionary.key(i), state(dictionary.value(i))));
                }
                yield members;
            }
            case SfItem item -> {
                Map<String, Object> stated = new LinkedHashMap<>();
                stated.put("bare_item", bare(item.bareItem()));
                stated.put("parameters", state(item.parameters()));
                yield stated;
            }
            case InnerList inner -> {
                Map<String, Object> stated = new LinkedHashMap<>();
                stated.put("inner_list", inner.items().stream().map(CaseValues::state).toList());
                stated.put("parameters", state(inner.parameters()));
                yield stated;
            }
            case Parameters parameters -> {
                List<Object> stated = new ArrayList<>();
                for (int i = 0; i < parameters.size(); i++) {
                    stated.add(pair(parameters.key(i), bare(parameters.value(i))));
                }
                yield stated;
            }
            default -> throw new IllegalArgumentException("no value of " + value.getClass());
        };
    }

    private static Map<String, Object> pair(String key, Object value) {
        Map<String, Object> pair = new LinkedHashMap<>();
        pair.put("key", key);
        pair.put("value", value);
        return pair;
    }

    /** The bare item as the suite states it: an Integer and a Date as digits, a Decimal in its shortest form. */
    static Map<String, Object> bare(BareItem value) {
        Map<String, Object> stated = new LinkedHashMap<>();
        switch (value) {
            case SfInteger(long n) -> stated.put("integer", Long.toString(n));
            case SfDecimal(BigDecimal n) -> stated.put("decimal", shortest(n));
            case SfString(String s) -> stated.put("string", s);
            case SfToken(String s) -> stated.put("token", s);
            case SfByteSequence octets -> stated.put("byte_sequence", HexFormat.of().formatHex(octets.value()));
            case SfBoolean(boolean b) -> stated.put("boolean", b);
            case SfDate(Instant instant) -> stated.put("date", Long.toString(instant.getEpochSecond()));
            case SfDisplayString(String s) -> stated.put("display_string", s);
        }
        return stated;
    }

    /** The suite's form of a Decimal: no leading zero but one before the point, no trailing zero but one after it. */
    static String shortest(BigDecimal n) {
        BigDecimal stripped = n.stripTrailingZeros();
        return (stripped.scale() < 1 ? stripped.setScale(1) : stripped).toPlainString();
    }
}
