package ma.emsi.taskmanager.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Analyseur et sérialiseur JSON léger écrit 100 % en Java standard (JDK pur),
 * respectant la règle de l'énoncé interdisant toute bibliothèque externe hors JDK, JavaFX et JDBC.
 */
public final class JsonMiniParser {

    private final String src;
    private int pos;

    private JsonMiniParser(String src) {
        this.src = src != null ? src : "";
        this.pos = 0;
    }

    public static Object parse(String json) {
        JsonMiniParser parser = new JsonMiniParser(json);
        parser.sauterEspaces();
        if (parser.pos >= parser.src.length()) {
            return null;
        }
        return parser.lireValeur();
    }

    public static String echapperChaine(String texte) {
        if (texte == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texte.length() + 16);
        for (int i = 0; i < texte.length(); i++) {
            char c = texte.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    /**
     * Extrait le texte généré depuis une réponse JSON de l'API Gemini Interactions (steps -> model_output -> content -> text).
     */
    @SuppressWarnings("unchecked")
    public static String extraireTexteInteractionGemini(String jsonReponse) {
        Object racineObj = parse(jsonReponse);
        if (!(racineObj instanceof Map<?, ?> racine)) {
            return "";
        }
        Object stepsObj = racine.get("steps");
        if (!(stepsObj instanceof List<?> steps)) {
            return "";
        }
        StringBuilder resultat = new StringBuilder();
        for (Object stepItem : steps) {
            if (!(stepItem instanceof Map<?, ?> step)) {
                continue;
            }
            if (!"model_output".equals(String.valueOf(step.get("type")))) {
                continue;
            }
            Object contentObj = step.get("content");
            if (!(contentObj instanceof List<?> contents)) {
                continue;
            }
            for (Object partItem : contents) {
                if (!(partItem instanceof Map<?, ?> part)) {
                    continue;
                }
                if ("text".equals(String.valueOf(part.get("type"))) && part.get("text") != null) {
                    resultat.append(part.get("text"));
                }
            }
        }
        return resultat.toString().trim();
    }

    private Object lireValeur() {
        sauterEspaces();
        if (pos >= src.length()) {
            return null;
        }
        char c = src.charAt(pos);
        return switch (c) {
            case '{' -> lireObjet();
            case '[' -> lireTableau();
            case '"' -> lireChaine();
            case 't', 'f' -> lireBooleen();
            case 'n' -> lireNull();
            default -> lireNombre();
        };
    }

    private Map<String, Object> lireObjet() {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // '{'
        sauterEspaces();
        if (pos < src.length() && src.charAt(pos) == '}') {
            pos++;
            return map;
        }
        while (pos < src.length()) {
            sauterEspaces();
            String cle = lireChaine();
            sauterEspaces();
            if (pos < src.length() && src.charAt(pos) == ':') {
                pos++;
            }
            Object val = lireValeur();
            map.put(cle, val);
            sauterEspaces();
            if (pos < src.length() && src.charAt(pos) == ',') {
                pos++;
            } else if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                break;
            } else {
                break;
            }
        }
        return map;
    }

    private List<Object> lireTableau() {
        List<Object> liste = new ArrayList<>();
        pos++; // '['
        sauterEspaces();
        if (pos < src.length() && src.charAt(pos) == ']') {
            pos++;
            return liste;
        }
        while (pos < src.length()) {
            liste.add(lireValeur());
            sauterEspaces();
            if (pos < src.length() && src.charAt(pos) == ',') {
                pos++;
            } else if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                break;
            } else {
                break;
            }
        }
        return liste;
    }

    private String lireChaine() {
        if (pos >= src.length() || src.charAt(pos) != '"') {
            return "";
        }
        pos++; // '"'
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') {
                break;
            }
            if (c == '\\' && pos < src.length()) {
                char esc = src.charAt(pos++);
                switch (esc) {
                    case '"', '\\', '/' -> sb.append(esc);
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (pos + 4 <= src.length()) {
                            String hex = src.substring(pos, pos + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Boolean lireBooleen() {
        if (src.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        }
        if (src.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        }
        pos++;
        return Boolean.FALSE;
    }

    private Object lireNull() {
        if (src.startsWith("null", pos)) {
            pos += 4;
        } else {
            pos++;
        }
        return null;
    }

    private Number lireNombre() {
        int debut = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                pos++;
            } else {
                break;
            }
        }
        String brut = src.substring(debut, pos).trim();
        if (brut.isEmpty()) {
            return 0;
        }
        try {
            if (brut.contains(".") || brut.contains("e") || brut.contains("E")) {
                return Double.parseDouble(brut);
            }
            return Long.parseLong(brut);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void sauterEspaces() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
            pos++;
        }
    }
}
