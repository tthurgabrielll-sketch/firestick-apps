# Checklist de validação no Firestick
- Instalar os APKs assinados. Confirmar banners 16:9 e nome Rádio/Internet.
- Rádio: áudio inicial Portal FM Corinto se fonte HTTPS confirmada; relógio, categorias, scroll, pesquisa por nome/categoria, troca e favoritos; pausa/retomada com outro app e desconexão Wi-Fi; verificar quantidade/identidade das rádios e consumo real.
- Internet: cinco atalhos, usar exclusivamente setas e botão central, cursor e foco, Voltar em dois cliques, histórico separado, abas, busca, logins, reprodução em tela cheia. Confirmar que links deliberados e login funcionam. Verificar bloqueio de domínios publicitários e popups, redirecionamento legítimo, comportamento YouTube e impacto em 4K.
- Rodar por várias horas, verificar RAM, armazenamento, cache e responsividade. Limpar cache sem apagar cookies e favoritos. Verificar atualizações sem assumir instalação silenciosa.
- Não considerar testes manuais concluídos até usar Firestick real. Registrar versão do Fire OS e resolução. Não declarar 100 rádios, bloqueio absoluto ou retenção de 450 MB como comprovados.

## Atualização 0.3.0
- Conferir layout Rádio Voz roxo em retrato e paisagem, player/estado real, categorias horizontais, lista rolável, foco e favoritos.
- Conferir Internet com dois níveis de quatro botões (Pesquisar, Google, YouTube, Twitch, PobreFlix, Multicanais HD/IM, FuteMAX), hora, data, contador e menu. Testar toque e controle Fire TV.
- Em WebView compatível, testar filtro de documento inicial em página local de testes sem conteúdo de terceiros, metadata adPlacements/playerAds/adSlots, e interrupção de vídeo identificado como anúncio; não afirmar cobertura absoluta do YouTube.


## Alexa / MediaSession 0.6.0
1. Instale o APK assinado com chave compatível. Abra o Rádio, toque uma estação e diga à Alexa para pausar/continuar, próxima/anterior. Confirme que título e status acompanham o serviço e que não há retorno indevido ao áudio anterior.
2. Abra Internet e inicie manualmente uma mídia HTML autorizada. Diga "Alexa, pause", "Alexa, continue", "Alexa, avance 10 segundos", "Alexa, volte 10 segundos". Compare a posição do player. Volte ao início do app e confirme que a sessão não mantém controle de mídia desativada.
3. Repita com Echo vinculado e pelo controle quando disponível. Teste também o SmartTube durante um vídeo com pausa, play, próximo/anterior e seek.
4. A abertura pelo nome e pesquisa global são verificações separadas de entrega do sistema. Não considerar a existência de um intent como prova de integração global.
5. Teste local do JavaScript: `node tests/web-media-check.js`. Teste físico pendente.
