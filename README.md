# Universe of Notes

Diário musical pessoal para Android: lembra o que você ouviu, sem
esperar o ano todo pelo Wrapped. Quem toca é o Spotify — aqui a
gente lembra. Nenhum botão de play, pular ou volume.

## O que tem

- **Radar** — registra neste celular o que toca no Spotify
  (acesso a notificações/sessão de mídia), com card "Tocando
  agora" só de exibição, Mais tocado no topo e Recentes com o
  looping agrupado numa linha expansível (horários e etiquetas:
  atividade · saída · lugar · origem). Importar/exportar JSON.
- **Biblioteca** — artistas, álbuns e playlists mais ouvidos
  primeiro, em grade de capas ou detalhes; tocar abre a lista de
  faixas só para ver. Nasce vazia: conecte o Spotify (somente
  leitura, OAuth PKCE com o seu próprio Client ID) ou importe um
  `snapshot.json`.
- **Mais** — Desafio só de votação, Tops por ano, Busca, Wrapped
  (mês/ano/sempre, grade de capas, cards em tela cheia), Histórico
  (importação do histórico de streaming do Spotify, formato
  endsong) e Atualizações.
- **Atualização automática** — botão "Buscar atualizações" e aviso
  ao abrir quando houver release mais nova em
  `lucasluankm/universe-of-notes` no GitHub. Só baixa o `.apk` da
  release desse repositório e abre o instalador do sistema; você
  confirma cada instalação.

## Privacidade

- Nenhum dado pessoal embutido: os assets são exemplos vazios.
- Plays, histórico, tokens e configurações ficam só no aparelho.
- Client ID do Spotify é o seu, colado no app; senha e Client
  Secret nunca são pedidos.
- Lugar (em casa × fora) sem GPS: trecho do nome do Wi-Fi de casa
  configurável em Atualizações; vazio = não marca.

## Build (sem Gradle)

Java puro, Android 8.0+ (minSdk 26, target 34).

Pré-requisitos: JDK 17 e Android SDK (platform 34, build-tools
34.0.0). Caminhos configuráveis por `JAVA_HOME`, `ANDROID_SDK`,
`OUT_DIR` e `KEYSTORE` (padrões em `~/workspace/tools`).

```bash
./build.sh
```

Roda os testes JVM, compila recursos/manifesto com aapt2, gera o
dex com d8, alinha e assina. A chave de assinatura fica fora do
repositório (`.gitignore` cobre `*.keystore` e afins) — para
atualizar por cima preservando os dados, use sempre a mesma chave.

## Versão

v2.24 — ícone novo (planeta azul com anel verde de ondas sonoras),
barra inferior só com borda na aba selecionada, layout responsivo
para telas menores (nada corta na aba Mais/Atualizações) e crédito
discreto em Mais. Instala por cima das versões anteriores
preservando plays e conexão.

Desenvolvido por Luke e Mirajane.
