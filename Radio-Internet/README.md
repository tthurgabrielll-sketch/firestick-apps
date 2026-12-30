# Rádio e Internet — versões 0.6.0
Apps Android nativos feitos para Fire TV e telefone, com as referências visuais enviadas pelo usuário. Android mínimo 7.1 (API 25); compile/target API 35. Sem biblioteca nativa incluída, Android ARM/ARM64 conforme o aparelho.

## Rádio
- Interface roxa, cabeçalho Rádio Voz, player grande com relógio, estado real do áudio, anterior/próxima/pausa, categorias horizontais, lista rolável e favoritos. Nome na tela de apps continua Rádio.
- Portal FM 100,5 Corinto fixa como favorita, primeira estação e início automático na primeira abertura independentemente da consulta de catálogo. Endereço recuperado da cópia do usuário em 23/12/2026. Media3 ExoPlayer, AAC/MP3/HLS, foco de áudio, serviço contínuo, reconexão e buffer de partida curto.
- 19 estações iniciais da cópia; busca automática de até 100 no catálogo público Radio Browser, com cache e manutenção da ordem das principais. Disponibilidade de todas não confirmada. Não substitui a Portal por outra emissora.
- Layout móvel em retrato ou paisagem, TV com foco destacado. Estações com respostas definitivas 404/410 na auditoria são removidas quando não há fonte alternativa; falhas persistentes de reprodução com rede validada suspendem a estação por 24 horas. Portal FM permanece fixa. O limite planejado é 50 MB; limpeza de cache não apaga favoritos.

## Internet
- Oito atalhos em duas fileiras, fundo azul escuro, relógio e data, contador de bloqueios, menu e limpeza de cache. Pesquisa, Google, YouTube, Twitch e os quatro endereços fornecidos pelo usuário; conteúdo de terceiros não validado, utilize fontes autorizadas.
- WebView do sistema, cursor/foco no Fire TV e toque em celular; Voltar no histórico → fecha aba sem histórico → Início → sair. Menu, favoritos, histórico, abas, voz quando disponível, fullscreen, cookies, segurança HTTPS e proteção.
- Bloqueio de domínios de publicidade, endpoints específicos verificáveis, pop-ups, redirecionamentos automáticos entre sites, filtros de elementos publicitários. WebView compatível recebe filtro no início do documento (AndroidX WebKit); filtro de metadados publicitários de respostas JSON do YouTube e bloqueio de anúncios detectados por estado visual do player. Se um anúncio identificável persistir, o vídeo é ocultado/mutado/pausado, permitindo recarregar. Nem todos os anúncios têm marcadores distinguíveis; a proteção não promete ausência absoluta. Não intercepta TLS, não modifica o vídeo nem DRM. Cache planejado 100 MB.

## Build
JDK 17, Gradle 8.9, SDK Android 35. Execute `bash tools/build.sh` na raiz, ou `FIRETV_APP=radio bash tools/build.sh`. Gradle usa dependências AndroidX Media3/WebKit. APKs assinados em dist/.
A ação GitHub, executada manualmente após publicação, prepara a versão 0.6.0 em Releases e gera SHA256SUMS.txt. Configure segredos privados FIRETV_KEYSTORE_BASE64, FIRETV_STOREPASS, FIRETV_KEYPASS e FIRETV_ALIAS para assinatura de atualização permanente; sem segredos, a chave de teste é temporária e pode exigir desinstalar a versão anterior. Nunca publique a chave.
## Testes
Compilação e verificação de assinatura/API pelo CI. Teste real no Firestick e celular: iniciar automaticamente a Portal FM, reproduzir rádios, rolar por controle remoto, conferir favoritos, navegar e testar filtros, verificar RAM/armazenamento, fontes externas e bloqueios. O HEAD do servidor da Portal confirma resposta de rede e tipo de conteúdo sem baixar áudio; não comprova reprodução.

## Novidades 0.6.0
Internet em tela cheia sem barra superior fixa, menu do controle mantém acesso às abas e configurações. Voz em português com encaminhamento entre apps quando a fala chega ao aplicativo; o Alexa do sistema depende dos recursos da Fire TV. A verificação automática GitHub fica desativada enquanto não houver endereço de publicação confirmado.


## Alexa nativa — 0.6.0
Rádio: comandos de play/pause/stop e próxima/anterior no MediaSession do serviço; estação sincronizada na atividade.
Internet: sessão Android e acesso direto aos elementos de mídia HTML da página visível, sem cliques artificiais. Suporta play/pause/seek quando o player permite. Não controla iframes de outra origem ou players proprietários; a mídia pode exigir interação inicial. A Alexa global continua responsável por resolver nomes de aplicativos e buscas.
Teste local: `node tests/web-media-check.js`. Confirme em dispositivo físico após o build.


## Internet 0.7.0 — Central da TV
Entrada explícita com.firetv.central.OPEN para busca/endereço/favoritos sem encaminhar para outro aplicativo. Rádio 0.6.0 permanece sem alteração. Veja [Central-TV](../Central-TV/README.md).

## Internet 0.8.0
Lista local de anúncios e rastreadores fixada em revisão, proteção de janelas e redirecionamentos, remoção de espaços de anúncio e links invisíveis suspeitos. Mudanças de domínio precisam de confirmação, salvo navegação explícita. Proteção por site pode ser ajustada quando atrapalhar conteúdo legítimo. Nenhum bloqueador garante 100%.
