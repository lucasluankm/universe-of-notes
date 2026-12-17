import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Carrega o assets/snapshot.json embutido (exemplo VAZIO, sem dados
 * pessoais desde a v2.23) e garante a estrutura: listas presentes e
 * vazias; biblioteca nasce vazia até conectar o Spotify/importar.
 *
 * Inclui um parser JSON mínimo só para o teste rodar na JVM comum,
 * sem Android e sem dependências.
 *
 * Uso: java -cp build/test-classes SnapshotTest assets/snapshot.json
 */
public class SnapshotTest {
    static int falhas = 0;

    static void espera(String nome, boolean ok, String detalhe) {
        System.out.println((ok ? "OK   " : "FALHA") + " " + nome + " (" + detalhe + ")");
        if (!ok) falhas++;
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        String caminho = args.length > 0 ? args[0] : "assets/snapshot.json";
        String json = new String(Files.readAllBytes(Paths.get(caminho)),
                StandardCharsets.UTF_8);
        Map<String, Object> raiz = (Map<String, Object>) new Parser(json).valor();

        espera("snapshot_origem = exemplo vazio",
                "exemplo vazio".equals(raiz.get("snapshot_origem")),
                String.valueOf(raiz.get("snapshot_origem")));
        espera("playlists_total = 0",
                ((Number) raiz.get("playlists_total")).intValue() == 0,
                String.valueOf(raiz.get("playlists_total")));
        for (String chave : new String[]{"playlists", "artistas", "albuns",
                "top2016", "top2017", "top2021", "top2022", "top2023",
                "top2024", "top2025", "top2026", "topAll"}) {
            conta(raiz, chave, 0);
        }
        espera("sem top2018/2019/2020 (nunca inventar)",
                !raiz.containsKey("top2018") && !raiz.containsKey("top2019")
                        && !raiz.containsKey("top2020"), "ausentes");

        System.out.println(falhas == 0 ? "\nTODOS OS TESTES DE SNAPSHOT PASSARAM"
                : "\n" + falhas + " FALHA(S)");
        System.exit(falhas == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    static void conta(Map<String, Object> raiz, String chave, int esperado) {
        Object v = raiz.get(chave);
        int n = v instanceof List ? ((List<Object>) v).size() : -1;
        espera(chave + " = " + esperado, n == esperado, "obtido=" + n);
    }

    /** Parser JSON mínimo (objetos, listas, textos, números, booleanos, null). */
    static class Parser {
        private final String s;
        private int i;
        Parser(String s) { this.s = s; }

        Object valor() { espacos(); return lerValor(); }
        private void espacos() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }
        private Object lerValor() {
            espacos();
            char c = s.charAt(i);
            if (c == '{') return objeto();
            if (c == '[') return lista();
            if (c == '"') return texto();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int inicio = i;
            while (i < s.length() && "-+0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            return Double.parseDouble(s.substring(inicio, i));
        }
        private Map<String, Object> objeto() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++; espacos();
            if (s.charAt(i) == '}') { i++; return m; }
            while (true) {
                espacos();
                String chave = texto();
                espacos(); i++; // ':'
                m.put(chave, lerValor());
                espacos();
                if (s.charAt(i++) == '}') break;
            }
            return m;
        }
        private List<Object> lista() {
            List<Object> l = new ArrayList<>();
            i++; espacos();
            if (s.charAt(i) == ']') { i++; return l; }
            while (true) {
                l.add(lerValor());
                espacos();
                if (s.charAt(i++) == ']') break;
            }
            return l;
        }
        private String texto() {
            StringBuilder sb = new StringBuilder();
            i++; // aspas iniciais
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') break;
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 't': sb.append('\t'); break;
                        case 'r': sb.append('\r'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(
                                    s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }
    }
}
