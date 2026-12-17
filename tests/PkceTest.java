import com.lucas.whatwasplaying.Pkce;

/**
 * Testes do OAuth PKCE na JVM: vetor oficial da RFC 7636, formato do
 * verifier e parâmetros da URL/corpos (sem client secret em lugar nenhum).
 */
public class PkceTest {
    static int falhas = 0;

    static void espera(String nome, boolean ok) {
        System.out.println((ok ? "OK   " : "FALHA") + " " + nome);
        if (!ok) falhas++;
    }

    public static void main(String[] args) {
        // Vetor de teste da RFC 7636, apêndice B.
        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
        espera("challenge RFC 7636",
                "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
                        .equals(Pkce.challenge(verifier)));

        String gerado = Pkce.gerarVerifier();
        espera("verifier tem 64 caracteres", gerado.length() == 64);
        espera("verifier só usa alfabeto permitido",
                gerado.matches("[A-Za-z0-9\\-._~]+"));
        espera("verifiers são diferentes",
                !Pkce.gerarVerifier().equals(Pkce.gerarVerifier()));
        espera("challenge sem padding nem +/",
                !Pkce.challenge(gerado).contains("=")
                        && !Pkce.challenge(gerado).contains("+")
                        && !Pkce.challenge(gerado).contains("/"));

        String url = Pkce.urlAutorizacao("meu-client-id", verifier, "estado123");
        espera("URL de autorização completa",
                url.startsWith("https://accounts.spotify.com/authorize?")
                        && url.contains("client_id=meu-client-id")
                        && url.contains("response_type=code")
                        && url.contains("code_challenge_method=S256")
                        && url.contains("code_challenge="
                                + "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
                        && url.contains("state=estado123")
                        && url.contains("user-top-read"));

        espera("sem escopo de controle (v2.18, só leitura)",
                !Pkce.ESCOPOS.contains("user-modify-playback-state")
                        && !Pkce.ESCOPOS.contains("playback"));
        espera("escopos de leitura mantidos",
                Pkce.ESCOPOS.contains("playlist-read-private")
                        && Pkce.ESCOPOS.contains("user-top-read")
                        && Pkce.ESCOPOS.contains("user-library-read")
                        && Pkce.ESCOPOS.contains("user-follow-read"));
        espera("URL não pede escopo de controle",
                !url.contains("user-modify-playback-state"));

        String troca = Pkce.corpoTrocaToken("meu-client-id", "codigo", verifier);
        espera("troca de token com verifier, sem secret",
                troca.contains("grant_type=authorization_code")
                        && troca.contains("code_verifier=" + verifier)
                        && !troca.contains("client_secret"));

        String renovacao = Pkce.corpoRenovacao("meu-client-id", "refresh123");
        espera("renovação sem secret",
                renovacao.contains("grant_type=refresh_token")
                        && renovacao.contains("refresh_token=refresh123")
                        && !renovacao.contains("client_secret"));

        System.out.println(falhas == 0 ? "\nTODOS OS TESTES PKCE PASSARAM"
                : "\n" + falhas + " FALHA(S)");
        System.exit(falhas == 0 ? 0 : 1);
    }
}
