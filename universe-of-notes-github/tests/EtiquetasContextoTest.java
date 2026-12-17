import com.lucas.whatwasplaying.EtiquetasContexto;

/**
 * Testes das etiquetas de contexto (v1.9): uma linha clara, sem
 * redundância — dormindo substitui andando/parado (nunca os dois
 * juntos), andando XOR parado, saída/lugar/origem em dimensões
 * separadas, origem rotulada como registro ("registrado pelo
 * celular/pela conta", nunca parecendo atividade), ausência omitida
 * sem inventar, e normalização de play antiga já gravada com a
 * combinação confusa (dormindo + parado).
 */
public class EtiquetasContextoTest {
    static int ok = 0, falhas = 0;
    static void check(boolean cond, String nome) {
        if (cond) { ok++; System.out.println("  ok  " + nome); }
        else { falhas++; System.out.println("FALHA " + nome); }
    }
    static void igual(String esperado, String obtido, String nome) {
        check(esperado.equals(obtido),
                nome + "  [esperado: \"" + esperado + "\" | obtido: \"" + obtido + "\"]");
    }

    public static void main(String[] args) {
        // ---- dormindo: só com TUDO junto (tela apagada + madrugada
        //      + carregando + tocando); qualquer sinal faltando, não.
        check(EtiquetasContexto.ehDormindo(true, 3, true, true),
                "dormindo: tocando + 3h + tela apagada + carregando");
        check(EtiquetasContexto.ehDormindo(true, 0, true, true),
                "dormindo: 0h ainda e madrugada");
        check(EtiquetasContexto.ehDormindo(true, 5, true, true),
                "dormindo: 5h59 ainda e madrugada");
        check(!EtiquetasContexto.ehDormindo(true, 6, true, true),
                "6h nao e mais madrugada: nao dormindo");
        check(!EtiquetasContexto.ehDormindo(true, 23, true, true),
                "23h nao e madrugada: nao dormindo");
        check(!EtiquetasContexto.ehDormindo(true, 3, false, true),
                "tela acesa de madrugada: nao dormindo");
        check(!EtiquetasContexto.ehDormindo(true, 3, true, false),
                "sem carregar de madrugada: nao dormindo");
        check(!EtiquetasContexto.ehDormindo(false, 3, true, true),
                "pausado de madrugada: nao dormindo");

        // ---- precedencia: dormindo vence parado E andando.
        igual("dormindo", EtiquetasContexto.atividade(true, "parado"),
                "dormindo vence parado (registro antigo dormindo+parado)");
        igual("dormindo", EtiquetasContexto.atividade(true, "andando"),
                "dormindo vence andando");
        igual("dormindo", EtiquetasContexto.atividade(true, "desconhecido"),
                "dormindo sem movimento conhecido continua dormindo");
        igual("dormindo", EtiquetasContexto.atividade(false, "dormindo · parado"),
                "movimento antigo 'dormindo - parado' normaliza p/ dormindo");

        // ---- andando XOR parado: um so, nunca os dois.
        igual("andando", EtiquetasContexto.atividade(false, "andando"),
                "andando sozinho");
        igual("parado", EtiquetasContexto.atividade(false, "parado"),
                "parado sozinho");
        igual("", EtiquetasContexto.atividade(false, "andando · parado"),
                "andando+parado contraditorio: omite, nao inventa");
        igual("", EtiquetasContexto.atividade(false, "desconhecido"),
                "movimento desconhecido: omite");
        igual("", EtiquetasContexto.atividade(false, null),
                "movimento ausente (null): omite");
        igual("", EtiquetasContexto.atividade(false, ""),
                "movimento vazio: omite");

        // ---- captura: play nova dormindo grava movimento desconhecido.
        igual("desconhecido", EtiquetasContexto.movimentoParaGravar(true, "parado"),
                "captura dormindo: movimento gravado e desconhecido");
        igual("desconhecido", EtiquetasContexto.movimentoParaGravar(true, "andando"),
                "captura dormindo andando: movimento desconhecido");
        igual("parado", EtiquetasContexto.movimentoParaGravar(false, "parado"),
                "captura acordado parado: grava parado");
        igual("andando", EtiquetasContexto.movimentoParaGravar(false, "andando"),
                "captura acordado andando: grava andando");
        igual("desconhecido",
                EtiquetasContexto.movimentoParaGravar(false, "andando · parado"),
                "captura contraditoria: grava desconhecido");

        // ---- saida: fone de ouvido (sem separar Bluetooth/fio) x alto-falante.
        igual("fone de ouvido", EtiquetasContexto.saida("fone de ouvido"),
                "saida fone de ouvido");
        igual("fone de ouvido", EtiquetasContexto.saida("fone"),
                "saida antiga 'fone' vira fone de ouvido");
        igual("alto-falante", EtiquetasContexto.saida("alto-falante"),
                "saida alto-falante");
        igual("", EtiquetasContexto.saida("fone · alto-falante"),
                "saida contraditoria: omite");
        igual("", EtiquetasContexto.saida("desconhecido"),
                "saida desconhecida: omite");
        igual("", EtiquetasContexto.saida(null), "saida ausente: omite");

        // ---- lugar: em casa x fora de casa.
        igual("em casa", EtiquetasContexto.lugar("em casa"), "lugar em casa");
        igual("fora de casa", EtiquetasContexto.lugar("fora de casa"),
                "lugar fora de casa (nao confunde com 'casa')");
        igual("", EtiquetasContexto.lugar("desconhecido"),
                "lugar desconhecido: omite");
        igual("", EtiquetasContexto.lugar(null), "lugar ausente: omite");

        // ---- origem: rotulada como registro, separada da atividade.
        igual("registrado pelo celular", EtiquetasContexto.origem("celular"),
                "origem celular rotulada como registro");
        igual("registrado pela conta", EtiquetasContexto.origem("conta"),
                "origem conta rotulada como registro");
        igual("registrado pelo celular e pela conta",
                EtiquetasContexto.origemSessao(true, true),
                "sessao mista: registrado pelo celular e pela conta");
        igual("", EtiquetasContexto.origem(null), "origem ausente: omite");
        igual("", EtiquetasContexto.origem(""), "origem vazia: omite");
        igual("", EtiquetasContexto.origem("desconhecido"),
                "origem desconhecida: omite, nao inventa");
        igual("", EtiquetasContexto.origemSessao(false, false),
                "sessao sem origem conhecida: omite");

        // ---- linha completa: atividade - saida - lugar - origem.
        igual("parado · fone de ouvido · em casa · registrado pela conta",
                EtiquetasContexto.linha(false, "parado", "fone de ouvido",
                        "em casa", "conta"),
                "antes 'conta - fone - parado - em casa', agora organizado");
        igual("dormindo · alto-falante · em casa · registrado pelo celular",
                EtiquetasContexto.linha(true, "parado", "alto-falante",
                        "em casa", "celular"),
                "play antiga dormindo+parado exibe so dormindo");
        igual("andando · fone de ouvido · fora de casa · registrado pelo celular",
                EtiquetasContexto.linha(false, "andando", "fone",
                        "fora de casa", "celular"),
                "andando fora de casa de fone, registrado pelo celular");
        igual("registrado pela conta",
                EtiquetasContexto.linha(false, "desconhecido", "desconhecido",
                        "desconhecido", "conta"),
                "sem contexto conhecido: so a origem, nada inventado");
        igual("", EtiquetasContexto.linha(false, null, null, null, null),
                "tudo ausente: linha vazia");
        igual("dormindo",
                EtiquetasContexto.linha(true, "andando", null, null, null),
                "dormindo sozinho, sem somar andando nem inventar resto");

        // ---- linha sem origem (cabecalho de sessao mostra a parte).
        igual("parado · fone de ouvido · em casa",
                EtiquetasContexto.linhaSemOrigem(false, "parado",
                        "fone de ouvido", "em casa"),
                "linha sem origem mantem atividade/saida/lugar");

        // ---- dimensao comum da sessao: so afirma se todas concordam.
        igual("parado", EtiquetasContexto.dimensaoComum("parado", "parado"),
                "sessao toda parada: afirma parado");
        igual("", EtiquetasContexto.dimensaoComum("parado", "andando"),
                "sessao parado+andando: nao afirma atividade");
        igual("", EtiquetasContexto.dimensaoComum("parado", ""),
                "sessao com play sem dado: nao afirma atividade");
        igual("", EtiquetasContexto.dimensaoComum(),
                "sessao vazia: nao afirma nada");

        System.out.println("EtiquetasContextoTest: " + ok + " ok, "
                + falhas + " falhas");
        if (falhas > 0) System.exit(1);
    }
}
