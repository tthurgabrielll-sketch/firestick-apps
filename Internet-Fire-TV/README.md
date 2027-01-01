# Internet — Fire TV Stick
Navegador Android nativo original, versionName 1.1.4, versionCode 106, Java 8 e SDK 35 (mín. API 22 — Fire OS 5 e posteriores, sujeito à WebView do aparelho). Uma WebView viva, seis abas suspensas, sem um motor Chromium separado. O ícone e banner azuis são opacos.

## Vídeo e filtros na versão 106

- Com o cursor no vídeo, dê dois toques em OK em até 450 ms ou escolha **Menu → Tela cheia do vídeo**. Voltar restaura a página. Se o player nativo abrir com imagem preta, tente **Menu → Tela cheia alternativa**.
- **Menu → Ajustar imagem** abre a tela cheia com o enquadramento escolhido. Imagem inteira preserva a proporção. Preencher pode cortar as bordas. Esticar pode deformar a imagem. Barras gravadas na transmissão podem permanecer.
- **Menu → Permitir anúncios neste site** pede confirmação e recarrega a página. A exceção permite anúncios e rastreadores enquanto se navega nesse domínio e termina ao trocar de domínio ou aba ou ir ao início. A VPN DNS, se ativa, continua operando. Para reverter antes, use **Voltar a bloquear anúncios**.
- O escudo do YouTube filtra listas de publicidade de respostas de player compatíveis e tenta usar o botão de pular quando disponível. Anúncios integrados ao vídeo e alterações do serviço podem escapar. O app preserva áudio, legendas e posição do conteúdo.
- O teste usa um clipe local, um player recortado e uma página com player de outra origem. O comportamento de sites reais depende da WebView, do player e da transmissão.

## Estrutura
- `app/src/main/AndroidManifest.xml`: launcher TV, landscape, intents da Central e instalador.
- `MainActivity.java`, `HomeView.java`, `TvUi.java`: UI, relógio, barra de endereço, D-Pad, tela cheia, abas e menus.
- `BookmarkStore.java`: favoritos e histórico local.
- `PointerLayer.java`: cursor sobre a WebView, aceleração e rolagem de borda.
- `FilterEngine.java`, `FilterStore.java`, `assets/seed_filters.txt`, `assets/shield.js`: filtros de rede e scripts.
- `CacheManager.java`: medição periódica e limpeza a partir de 70 MiB.
- `CentralUpdater.java`, `UpdateProvider.java`: atualização interna verificada e entrega ao instalador do Fire OS.
- `tests/PolicyTest.java`: testes de política e filtros.
- `tv-update.json`: manifesto de atualização na raiz da branch, preenchido pelo fluxo central-sign.

## Controle remoto
Setas navegam a Home; OK abre, OK longo ou Menu em favorito dá acesso a edição, ordem, exclusão e espelhos. Na página, setas movem o cursor (rolagem nas bordas) e OK clica. Menu traz ações sem depender de toque. Voltar fecha vídeo em tela cheia, volta no histórico, fecha a aba sem histórico quando há outras, retorna à Home e só então sai. Páginas abrem sem cabeçalho por padrão; Menu abre ações diretamente, incluindo pesquisa/endereço, escudo e opção de mostrar a barra. Modo foco/cursor permite foco HTML nativo. Teclas de mídia controlam vídeos acessíveis na página principal. A troca de abas suspende a página e restaura seu histórico quando possível; mídia em aba inativa não continua tocando.

## Escudo
O filtro local está ativo desde o primeiro uso. EasyList e EasyPrivacy são consultadas por HTTPS, fora da thread da interface, aproximadamente diariamente quando o app é iniciado. Implementação própria de subconjunto ABP: hosts ancorados, hosts file, exceções incondicionais, third-party simples e prefixos de caminho e padrões ancorados simples com um curinga ou separadores, incluindo third-party em caminhos. Regras complexas, procedurais, regex fornecidas pela lista e opções de tipo/domínio não suportadas são ignoradas. A última lista válida é carregada antes da atualização de rede. Acesso externo a apps, pop-ups, iframes publicitários e redirecionamentos inesperados são bloqueados; redirecionamentos automáticos entre hosts são recusados silenciosamente (exceto canonicalização www); links externos acionados por gesto real pedem confirmação (exceto resultados de busca Google e fluxo oficial do YouTube); endereços digitados continuam permitidos. Para destinos legítimos bloqueados, abra o endereço explicitamente ou temporariamente desative o escudo. Diálogos JavaScript são suprimidos quando o escudo está ativo. Rede inicial e service workers passam pelos filtros quando suportados; redirecionamentos de subrecursos, blob/data, respostas internas e anúncios na mesma origem não são integralmente interceptáveis pela API. CSS e script no início do documento quando suportado, com fallback em onPageCommitVisible/Finished. YouTube: endpoints conhecidos, ocultação de banners e tentativa de clicar em Pular anúncio quando o player identifica publicidade; não silencia ou pula o conteúdo. Sem garantia de bloqueio absoluto, reprodução perfeita ou login no YouTube; não bloqueia o domínio googlevideo.com inteiro. Escudo pode ser desativado se necessário. Contagem = solicitações de rede e popups/redirects observados, não anúncios únicos; não inclui todos os bloqueios cosméticos em frames.

## Armazenamento e privacidade
Medição de disco em worker a cada 30 s e após carregamento; 70 MiB = 73.400.320 bytes. Limpa cache via API da WebView e temporários próprios, mantendo cookies, favoritos, Local Storage e IndexedDB. O perfil completo e uso de origem são exibidos separadamente: 70 MiB é orçamento de cache, não teto garantido de todos os dados persistentes. Deletar todo WebStorage automaticamente pode desconectar usuários, por isso é ação manual explícita. A WebView ativa é pausada no background e liberada ao destruir activity; sem analytics. Filtros e preferências ficam em filesDir. Não há bypass de SSL. HTTP legado permitido para endereços digitados; atualização somente HTTPS.

## Compilar
Abra Internet-Fire-TV no Android Studio, JDK 17, Android SDK 35, AGP 8.7.3 e Gradle 8.9. Também:
```sh
gradle :app:assembleDebug
gradle :app:assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
A versão debug não compartilha a assinatura da Central; para instalar atualizações oficiais use o APK assinado pela Central e a mesma identidade de pacote. Não publique a chave. Use o instalador nativo (o Fire OS exige confirmação/instalação de fontes desconhecidas; não há instalação silenciosa ou relançamento garantido sem privilégio). Em uma instalação anterior assinada por outra chave, pode ser necessário migrar de forma explícita. Não desinstale sem preservar dados.

## Central de publicação
Branch `internet-fire-tv`, pacote `com.firetv.internet`, workflow Internet Fire TV - build, chave permanente da Central Fire TV, release `central-internet-N/Internet-N.apk`. Verifica código crescente, origem de build, pacote, ausência de debuggable, SHA-256 do APK e certificado. O app busca o manifesto na branch e valida o mesmo certificado antes de solicitar instalação. A Central de voz existente pode encaminhar o intent com.firetv.central.OPEN. Não substitui os outros apps.

## Referências técnicas
Arquitetura independente inspirada nas ideias e documentação/código consultados de [BraveFire TV (MIT)](https://github.com/n3ur0m4ncr/brave-fire-tv), [mkTV (Apache-2.0)](https://github.com/MKTVHub/mkTV), [PanGalacticMonkey Slim (GPL-3.0)](https://github.com/burnSYMBOL/PanGalacticMonkey) e [Ember](https://github.com/BPRVT/Ember) (licença não identificada na metadata consultada). Nenhum trecho de código ou identidade visual de terceiros foi copiado; as ideias foram implementadas de forma própria. EasyList/EasyPrivacy são fontes externas atualizadas no dispositivo; não são redistribuídas neste projeto. 
Favoritos fornecidos pelo usuário não foram validados em condições reais e podem mudar; use fontes autorizadas.

## Testes
```sh
mkdir -p /tmp/internet-tests
javac -d /tmp/internet-tests app/src/main/java/com/firetv/internet/{Urls,FilterEngine,DnsPacket,BookmarkOrder}.java tests/PolicyTest.java
java -cp /tmp/internet-tests com.firetv.internet.PolicyTest
node --check app/src/main/assets/shield.js
node --check app/src/main/assets/player.js
node tests/shield-test.cjs
```
Teste físico do Fire Stick, login e reprodução em todos os sites, efetividade dos filtros em YouTube, e stress prolongado de cache exigem validação no aparelho.

## Tela inicial 1.1.0
Pesquisa diretamente no Google (ou URL digitada), cartões horizontais dos favoritos preservados e atalhos inferiores. Os favicons são obtidos das páginas visitadas (WebView ou favicon.ico da própria origem HTTPS, sem terceiros); até estarem disponíveis, são usados símbolos/iniciais locais. Não se conecte a todos os favoritos automaticamente ao abrir a Home.

## VPN DNS opcional
O botão VPN na Home ou Configurações pede confirmação e autorização Android. VpnService limita o túnel à aplicação Internet e somente ao endereço virtual DNS IPv4 10.111.0.1; o restante do tráfego não é tunelado. Bloqueia domínios usando as regras globais locais; DNS permitido é enviado ao resolver Cloudflare 1.1.1.1 por HTTPS, com validação TLS normal, sem registro de consultas pelo app. Não altera IP público e não descriptografa sites. Pode substituir outra VPN ativa do dispositivo. Suporta consultas DNS UDP IPv4; DNS TCP, DNS privado/sobre HTTPS próprio de páginas, conexões por IP, CNAME e anúncios na mesma origem não são completamente filtrados. Quatro falhas consecutivas do resolver encerram a VPN para restaurar navegação; o escudo WebView continua. Esta função exige teste físico no Fire OS e consentimento do usuário.

## Correções 1.1.1
- Canonicalização www/m/mobile e fluxos de Google/YouTube permitidos sem autorizar domínios externos arbitrários. Recursos essenciais do player YouTube têm proteção contra falsos positivos; a CDN de vídeo pode carregar também publicidade, que não é possível separar apenas por DNS.
- Links de janela nova clicados conscientemente abrem na mesma aba; pop-ups programáticos e janelas novas nativas continuam bloqueados. Seletores cosméticos genéricos que podiam ocultar players removidos. Não silencia nem move a posição de vídeos.
- Fullscreen sobre WebView ainda anexada; limpeza automática de cache quando em Home, e não no meio da reprodução. Manual permanece disponível.
- Menu Diagnóstico: erro de rede/HTTP, compatibilidade temporária por domínio (cookies de terceiros e menos CSS, mantém filtros de rede), e teste sem VPN mediante confirmação. A VPN agora vincula consultas HTTPS à rede física e tem resolver secundário.
- Testes de política e JavaScript, compilação CI; reprodução e login no aparelho exigem validação real.

## Revisão de estabilidade 1.1.2
- Ordem inicial de favoritos migrada uma vez, mantendo atalhos adicionais e alterações posteriores. Adicionar aparece depois dos seis primeiros.
- Voltar do controle remoto autoriza o destino do histórico; WebView não grava callback de finalização de página anterior. Service worker não retém Activity destruída; coleta de contagem de bloqueios dispensada quando barra está oculta.
- VPN realiza teste DNS HTTPS antes de assumir o DNS, valida a pergunta das respostas, desliga com motivo visível em caso de DNS TCP não suportado ou falhas. O escudo permanece ativo.
- Atualizador fecha progresso ao destruir Activity, não usa resultado de uma verificação anterior e continua exigindo assinatura/pacote/hash.
- Política automatizada cobre ordenação, mapeamento de cliques, DNS/redirect e JavaScript. Teste físico de sites e reprodução não substituído pelo build.

## Versão 105
- Compatibilidade de instalação a partir de API 22; API 26/28 protegidas, notificação VPN e verificação de certificado legadas. A WebView antiga pode não suportar sites modernos.
- Diagnóstico HTML5 e mensagem explícita quando o YouTube exige verificação de conta; não contorna a exigência do servidor.
- Confirmação de destino externo para reduzir cliques que abrem outra página. O escudo de rede permanece ligado.
- Instalação, filtros e carregamento do vídeo verificados no Android API 25 (execuções 53132420139 e 53132970660); a reprodução por D-Pad ficou inconclusiva devido a diálogos do Android e falha do Pixel Launcher do emulador. A validação integral do player controlado é executada na API 30 antes da assinatura Central.
