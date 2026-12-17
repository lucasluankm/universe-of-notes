import com.lucas.whatwasplaying.PosicaoTela;

/**
 * Testes da preservação de rolagem (bug da v1.3: expandir uma sessão
 * no Radar jogava a tela para o topo e Lucas tinha que descer tudo
 * de novo; fechar idem).
 */
public class PosicaoTelaTest {
    private static int ok = 0, total = 0;

    private static void confere(String nome, int esperado, int obtido) {
        total++;
        if (esperado == obtido) { ok++; }
        else System.out.println("FALHOU: " + nome
                + " esperado=" + esperado + " obtido=" + obtido);
    }

    public static void main(String[] args) {
        PosicaoTela p = new PosicaoTela();

        // Primeira visita a uma aba: topo.
        confere("primeira visita ao radar", 0, p.aoMostrar("agora", "radar", 0));

        // Desceu até a sessão da Sabrina e expandiu (mesma aba): fica.
        confere("expandir sessao mantem o lugar", 2400,
                p.aoMostrar("radar", "radar", 2400));
        // Fechou a sessão (mesma aba de novo): continua no mesmo lugar.
        confere("fechar sessao mantem o lugar", 2450,
                p.aoMostrar("radar", "radar", 2450));
        // Filtro/busca dentro do Radar também é mesma aba.
        confere("filtro mantem o lugar", 800, p.aoMostrar("radar", "radar", 800));

        // Foi para a Biblioteca e voltou: Radar lembra onde estava.
        confere("biblioteca primeira vez", 0, p.aoMostrar("radar", "biblioteca", 800));
        confere("voltar ao radar restaura", 800,
                p.aoMostrar("biblioteca", "radar", 1500));
        // E a Biblioteca lembra a posição dela.
        confere("voltar a biblioteca restaura", 1500,
                p.aoMostrar("radar", "biblioteca", 800));

        // Sub-aba/ano dentro da Biblioteca: mesma aba, mesmo lugar.
        confere("trocar categoria mantem o lugar", 1500,
                p.aoMostrar("biblioteca", "biblioteca", 1500));

        // Rolagem negativa (overscroll) nunca vira posição guardada.
        confere("overscroll vira zero", 0, p.aoMostrar("desafio", "desafio", -50));
        confere("posicao guardada do desafio", 0, p.posicaoDe("desafio"));

        System.out.println("PosicaoTela: " + ok + "/" + total + " testes OK");
        if (ok != total) System.exit(1);
    }
}
