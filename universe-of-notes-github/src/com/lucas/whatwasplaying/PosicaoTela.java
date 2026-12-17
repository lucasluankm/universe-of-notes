package com.lucas.whatwasplaying;

import java.util.HashMap;
import java.util.Map;

/**
 * Guarda a posição de rolagem de cada aba para a tela não pular para
 * o topo quando Lucas interage com uma lista (expandir/fechar sessão,
 * filtro, busca, categoria, ano) nem quando troca de aba e volta.
 *
 * Java puro de propósito: a regra dá para testar na JVM, sem Android.
 * A MainActivity só pergunta "para onde rolo ao mostrar esta aba?"
 * e aplica a resposta depois que a tela nova é montada.
 */
public final class PosicaoTela {

    private final Map<String, Integer> posicoes = new HashMap<>();

    /**
     * Registra onde a aba atual estava e devolve para onde a próxima
     * deve rolar:
     * - mesma aba (interação dentro da lista): fica exatamente onde estava;
     * - outra aba: volta para onde ela foi deixada (0 na primeira visita).
     */
    public int aoMostrar(String abaAtual, String novaAba, int rolagemAtual) {
        if (abaAtual != null && !abaAtual.isEmpty()) {
            posicoes.put(abaAtual, Math.max(0, rolagemAtual));
        }
        if (novaAba == null || novaAba.isEmpty()) return 0;
        Integer salva = posicoes.get(novaAba);
        return salva == null ? 0 : salva;
    }

    /** Posição guardada de uma aba (0 se nunca foi visitada). */
    public int posicaoDe(String aba) {
        Integer salva = posicoes.get(aba);
        return salva == null ? 0 : salva;
    }
}
