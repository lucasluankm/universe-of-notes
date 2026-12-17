package com.lucas.whatwasplaying;

import java.util.Locale;

/**
 * Etiquetas de contexto de uma play, em Java puro (testável na JVM):
 * uma linha clara, sem redundância, dizendo exatamente o que Lucas
 * estava fazendo — sem inventar o que não foi registrado.
 *
 * São quatro dimensões separadas, sempre nesta ordem:
 *   1. atividade: dormindo OU andando OU parado (uma só);
 *   2. saída:     fone de ouvido OU alto-falante (sem separar
 *                 Bluetooth de fio);
 *   3. lugar:     em casa OU fora de casa (Wi-Fi, sem GPS);
 *   4. origem:    quem registrou a play — "registrado pelo celular"
 *                 ou "registrado pela conta". Origem NÃO é atividade,
 *                 por isso vai por último e com o verbo "registrado",
 *                 para nunca parecer que Lucas estava "conta".
 *
 * Precedência da atividade: "dormindo" SUBSTITUI andando/parado.
 * Nunca aparece "dormindo · parado" nem "dormindo · andando", e
 * andando/parado são exclusivos (XOR). Isso vale na captura (play
 * nova dormindo grava movimento "desconhecido") e na exibição:
 * plays antigas já gravadas com a combinação confusa são
 * normalizadas aqui, sem reescrever o banco.
 *
 * Sem dado (null, vazio, "desconhecido" ou valor contraditório),
 * a dimensão é omitida — nunca chutamos contexto ausente.
 */
public final class EtiquetasContexto {

    private EtiquetasContexto() { }

    // ---------------------------------------------------------- atividade

    /**
     * Dormindo só com TUDO junto: tela apagada + madrugada (0h–5h59)
     * + carregando + música tocando. Um sinal sozinho não prova nada.
     */
    public static boolean ehDormindo(boolean tocando, int horaDoDia,
                                     boolean telaApagada, boolean carregando) {
        return tocando && telaApagada && carregando
                && horaDoDia >= 0 && horaDoDia < 6;
    }

    /**
     * A atividade exibida, uma só: dormindo vence andando/parado
     * (inclusive em registro antigo com os dois gravados); sem
     * dormindo, andando XOR parado; movimento contraditório
     * ("andando · parado") ou desconhecido é omitido.
     */
    public static String atividade(boolean dormindo, String movimento) {
        String m = normalizar(movimento);
        if (dormindo || m.contains("dormindo")) return "dormindo";
        boolean andando = m.contains("andando");
        boolean parado = m.contains("parado");
        if (andando == parado) return ""; // nenhum, ou os dois: omite
        return andando ? "andando" : "parado";
    }

    /**
     * Movimento a gravar numa play nova/importada: dormindo apaga o
     * movimento (ele é substituído, não somado); o resto só grava
     * andando/parado quando é um dos dois, sem contradição.
     */
    public static String movimentoParaGravar(boolean dormindo, String movimento) {
        String a = atividade(dormindo, movimento);
        return ("andando".equals(a) || "parado".equals(a)) ? a : "desconhecido";
    }

    // -------------------------------------------------------------- saída

    /** Fone de ouvido (Bluetooth ou fio, sem separar) × alto-falante. */
    public static String saida(String saida) {
        String s = normalizar(saida);
        boolean fone = s.contains("fone");
        boolean alto = s.contains("alto");
        if (fone == alto) return ""; // nenhum, ou os dois: omite
        return fone ? "fone de ouvido" : "alto-falante";
    }

    public static String saidaParaGravar(String saida) {
        String s = saida(saida);
        return s.isEmpty() ? "desconhecido" : s;
    }

    // -------------------------------------------------------------- lugar

    /** Em casa × fora de casa (inferido pelo Wi-Fi, sem GPS). */
    public static String lugar(String lugar) {
        String l = normalizar(lugar);
        boolean fora = l.contains("fora");
        boolean casa = l.contains("em casa") || l.equals("casa");
        if (fora == casa) return ""; // nenhum, ou os dois: omite
        return casa ? "em casa" : "fora de casa";
    }

    public static String lugarParaGravar(String lugar) {
        String l = lugar(lugar);
        return l.isEmpty() ? "desconhecido" : l;
    }

    // ------------------------------------------------------------- origem

    /**
     * Quem registrou a play, rotulado como registro — nunca como
     * atividade. Valor desconhecido/ausente é omitido.
     */
    public static String origem(String fonte) {
        String f = normalizar(fonte);
        boolean celular = f.contains("celular");
        boolean conta = f.contains("conta");
        return origemSessao(celular, conta);
    }

    /** Origem de uma sessão (pode misturar plays das duas fontes). */
    public static String origemSessao(boolean temCelular, boolean temConta) {
        if (temCelular && temConta) return "registrado pelo celular e pela conta";
        if (temCelular) return "registrado pelo celular";
        if (temConta) return "registrado pela conta";
        return "";
    }

    // -------------------------------------------------------- linha pronta

    /** Linha completa: atividade · saída · lugar · origem. */
    public static String linha(boolean dormindo, String movimento,
                               String saida, String lugar, String fonte) {
        return juntar(atividade(dormindo, movimento), saida(saida),
                lugar(lugar), origem(fonte));
    }

    /** Linha sem a origem (quando ela é mostrada à parte, ex.: sessão). */
    public static String linhaSemOrigem(boolean dormindo, String movimento,
                                        String saida, String lugar) {
        return juntar(atividade(dormindo, movimento), saida(saida), lugar(lugar));
    }

    /**
     * Dimensão comum a uma sessão inteira: só devolve o valor se
     * TODAS as plays tiverem o mesmo valor conhecido. Se uma play
     * estava andando e outra parada (ou alguma sem dado), a sessão
     * não afirma atividade nenhuma — cada play mostra a sua.
     */
    public static String dimensaoComum(String... valores) {
        if (valores == null || valores.length == 0) return "";
        String comum = valores[0] == null ? "" : valores[0];
        if (comum.isEmpty()) return "";
        for (String v : valores) {
            if (!comum.equals(v)) return "";
        }
        return comum;
    }

    /** Junta só as partes conhecidas, com " · " entre elas. */
    public static String juntar(String... partes) {
        StringBuilder sb = new StringBuilder();
        for (String p : partes) {
            if (p == null || p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(p);
        }
        return sb.toString();
    }

    private static String normalizar(String texto) {
        return texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT);
    }
}
