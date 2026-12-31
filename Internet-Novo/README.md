# Internet — Fire TV (novo aplicativo independente)

Navegador Fire TV nativo v1.5.0 com sete cartões de sites e uma lupa que abre a página inicial real do Google; relógio grande local em 24 horas; ícone e banner pretos com a palavra Internet. O motor é o Android System WebView instalado no aparelho; o APK não depende do navegador Silk e não inclui transmissões, vídeos, listas IPTV ou conteúdo dos sites. Os endereços são atalhos de navegação, não fontes verificadas. Use apenas conteúdo autorizado.

## Controle remoto
- Direcionais e OK: grid de início, cursor no navegador, clique e rolagem nas bordas da tela.
- Menu (☰): foco da barra superior; pressionar novamente com foco na barra oculta os controles.
- Enquanto o cursor estiver sobre o player, dois toques no OK em até 500 ms tentam a API de tela cheia do vídeo ou de iframe que declara permissão. Se o player apenas aceitar a página inteira, a barra do navegador é ocultada. Primeiro toque é normal; quando o motor permite injeção em todos os frames, o segundo toque é entregue ao frame e um vídeo HTML identificado é iniciado se estiver pausado (sem alternar para pausa). No modo compatível, o navegador tenta play() e tela cheia diretamente no elemento acessível. Em players opacos que recusam play() ou tela cheia, o cursor permanece disponível para clicar no Play. Voltar restaura a barra ou sai do vídeo em tela cheia antes de navegar no histórico.
- Proteção: contadores locais, estado da injeção antecipada e limpeza de cache.
- Pesquisa: use a lupa para abrir diretamente https://www.google.com/ e digite no campo da página do Google com o teclado do sistema. Não há campo de pesquisas/endereço na interface do aplicativo. A barra do navegador usa ícones e apenas mostra o domínio atual em texto. Sem barra inferior.

## Proteção
- Filtragem nativa de requisições (antes do download) baseada em domínios, caminhos publicitários e sinais explícitos de mídia de anúncios; recursos legítimos na CDN compartilhada são preservados.
- WebView document-start quando suportado; fallback no WebView antigo. Bloqueio de pop-ups, aplicativos externos, esquemas perigosos, cookies de terceiros, conteúdo misto e SSL inválido. Filtro de Service Worker em API 24+.
- Publicidade de apostas: filtro de domínios com TLDs/labels identificáveis, redes de anúncios e caminhos publicitários. Links Telegram/encurtadores dos portais informados são bloqueados para evitar os redirecionamentos promocionais observados; outros sites continuam com confirmação de mudança de domínio. Não bloqueia apenas a substring "bet" em nomes comuns.
- Filtro cosmético independente em JavaScript compatível com WebView antigo, com observação de mudanças do DOM, banners de bônus/Telegram por texto e classes reconhecidas, anúncios em overlays e tratamento de iframes quando o motor permite. Contexto explicitamente publicitário pode ser ocultado; QR code suspeito porém ambíguo recebe apenas aviso, nunca é escaneado ou usado para completar uma verificação. CAPTCHA/Turnstile/reCAPTCHA/hCaptcha legítimos são preservados.
- Redirecionamentos automáticos para outros domínios são bloqueados; navegação externa por clique requer confirmação. Essa política pode exigir abrir manualmente alguns endereços legítimos. Ações iniciadas pela própria página no mesmo domínio podem não ser distinguíveis de navegação normal.
- YouTube: bloqueio de endpoints reconhecidos e remoção de campos explícitos de publicidade e renderizadores da resposta do player antes do consumo. Sem acelerar, mutar ou clicar em “pular anúncio”. Não manipula a taxa de reprodução.
- Não é possível garantir ausência integral de anúncios, carregamento imediato, compatibilidade de todos os players ou que URLs informadas continuem acessíveis. WebView antigo e anúncios servidos no mesmo fluxo de vídeo podem limitar o filtro. O YouTube muda sem aviso. Não há autenticação Google garantida em WebView. Alguns sites podem recusar navegador embutido, cookies de terceiros ou proteção rigorosa.
- Não envia estatísticas ou histórico a nenhum servidor do aplicativo. Não instala certificado, VPN, DNS ou interceptação TLS.
## Atualizações comunitárias de bloqueio
- HaGeZi Multi NORMAL e Pop-Up Ads, fontes públicas mantidas pelo projeto: https://github.com/hagezi/dns-blocklists . O navegador baixa somente os arquivos de domínios, por HTTPS, na abertura e a cada 12 horas quando está na tela inicial ou retorna da navegação, sem competir com streaming ativo; se uma atualização falhar, tenta novamente após uma hora e preserva a última lista válida. O escudo mostra data, quantidade efetivamente armazenada e estado, e oferece atualização manual.
- As regras são interpretadas localmente, sem enviar destinos visitados ao fornecedor e sem instalar DNS, VPN ou certificado. São dados, nunca JavaScript executável. Para reduzir impacto de armazenamento e memória, uso de índice ordenado de hashes de 64 bits com limite de 400 mil entradas (~3,2 MB no disco; atualização atômica pode usar outro arquivo temporário desse tamanho). A primeira atualização pode levar alguns segundos; filtros locais funcionam sem conexão ao servidor.
- Regras comunitárias valem para domínios externos à página atual, preservando a navegação que o usuário escolheu e os recursos essenciais de login, vídeo e verificações; filtros publicitários locais ainda valem. Podem ocorrer falsos positivos ou anúncios não listados. Regras de rede não eliminam todo anúncio embutido no mesmo fluxo de mídia.
- Regra específica Chillbet por identidade de domínio e nomes de material publicitário; assinatura relatada do QR (frase de robô, QR, selo 18+) nos portais indicados. Não escaneia nem resolve verificações reais; fora desse contexto, QR ambíguo recebe apenas aviso. O conteúdo dos anúncios e o comportamento físico ainda precisam de teste no aparelho.

## Armazenamento: orçamento de 70 MB
- Verificação a cada 30 segundos na página inicial e a cada 90 segundos durante navegação, em thread de trabalho. Em API 26+, StorageStatsManager mede somente o próprio pacote (APK e dados, incluindo cache; não somamos cache duas vezes). Em versões anteriores ou em caso de erro, usamos estimativa de APK e diretórios privados/específicos do app. Exibição disponível no escudo de proteção.
- Ao atingir 70 MiB (70 × 1024² bytes), sinaliza pressão e solicita limpeza no próximo momento seguro. Mantém o cache normal para não forçar novos downloads durante reprodução. Restaura o estado de pressão ao baixar para 56 MiB, evitando oscilação.
- Limpeza por WebView.clearCache(true) e apenas o diretório temporário próprio internet-tmp. Não apaga cookies, sessões, histórico, WebStorage, bancos de dados, preferências ou dados de login. Não limpa dados de outros apps.
- Limpeza automática no início ou quando não há mídia ativa ou quadro incorporado; se houver vídeo, iframe, carregamento ou tela cheia, aguarda um momento mais seguro ou o retorno à página inicial. Intervalo mínimo de 3 minutos entre limpezas automáticas. A política não recarrega a página nem encerra o player.
- O orçamento é um gatilho, não uma cota rígida: dados persistentes necessários e caches internos podem, em alguns aparelhos, exceder 70 MiB. Não sacrificamos logins ou preferências para forçar um limite impossível. O aviso de pressão continua ativo; o cache normal evita downloads desnecessários.

## Build
JDK 17, SDK 35, Gradle 8.9 e Android Gradle Plugin 8.7.3. Android 5.1/API 22+; código Java, sem bibliotecas nativas (ARM 32/64).
Executar `gradle :app:assembleRelease` a partir desta pasta. Workflow separado compila, testa as regras e valida a assinatura do APK, publicando um candidato para instalação no Fire TV. O candidato usa uma chave temporária; a próxima compilação poderá exigir desinstalação em vez de atualização. Não publique chaves privadas.

## Testes
```sh
javac -d /tmp/internet-tests app/src/main/java/br/com/internet/novo/Protection.java tests/ProtectionTest.java
java -cp /tmp/internet-tests br.com.internet.novo.ProtectionTest
node tests/protection.test.cjs
javac -d /tmp/internet-tests app/src/main/java/br/com/internet/novo/StoragePolicy.java tests/StoragePolicyTest.java
java -cp /tmp/internet-tests br.com.internet.novo.StoragePolicyTest
node tests/ui-guard.test.cjs
node tests/CosmeticRulesTest.cjs
javac -d /tmp/internet-tests app/src/main/java/br/com/internet/novo/RemoteGesture.java tests/RemoteGestureTest.java
java -cp /tmp/internet-tests br.com.internet.novo.RemoteGestureTest
# Com Chrome/Chromium instalado:
CHROMIUM_PATH=/usr/bin/google-chrome node tests/ad-player-dom.test.cjs
```
A compilação e os testes unitários não comprovam bloqueio em tempo real em todos os sites. Validação física Fire TV, navegação D-pad, tela cheia, player e velocidade continuam sendo necessárias.

## Inspeção de páginas iniciais — 30/12/2026
Inspeção passiva das seis páginas iniciais, sem iniciar streams, sem clicar em anúncios e sem testar reprodução:
- FuteMAX: Google Tag Manager e Cloudflare Insights (rastreamento), sem slots de publicidade visíveis no DOM da página inicial.
- Multicanais .im: redirecionou para multicanaishd.ad; aceitamos exclusivamente essa transição de domínio observada. Foi identificado `.mc-bonus-banner`.
- Multicanais HD .download: dois elementos `.mc-unitv-banner`.
- Pobreflix TV: scripts t.dtscout.com, whos.amung.us, waust.at, cdn77.srv224.com e Cloudflare Insights.
- Filme Favoritos: scripts externos cobjgfhzex.com, rrjriecnmtsf.com, distribuição CloudFront específica d2klx87bgzngce.cloudfront.net, intelligenceadx.com, tagivi.com, mamshirt.com, createlouisville.org e Histats.
- Pobreflix MBA: scripts dtscout, dtscdn, contadores de terceiros, Tynt, Crowd Control, mrktmtrcs, waust.at, cdn77.srv224.com e Cloudflare Insights.

Os domínios observados foram adicionados ao filtro preventivo de terceiros; a identificação de scripts externos não prova que todos sejam maliciosos ou publicitários. O filtro não bloqueia serviços inteiros de CDN compartilhados. A eficácia no aparelho físico ainda precisa de validação. Novos domínios poderão aparecer.

A versão 1.2 incorpora o relato com banner de bônus e QR code observado após Play. Os testes DOM utilizam páginas sintéticas, sem abrir transmissões reais. A tela cheia do player depende da permissão/API do site e da versão do WebView; em casos incompatíveis permanece disponível o modo de página sem barra.

## Internet 1.4 — ajustes de player e desempenho
- Cursor independente sobre a tela cheia nativa, setas/OK encaminhados à view do player. Voltar restaura navegação.
- Remoção de barras residuais estreitas com X apenas quando existe elemento publicitário confirmado ou marcador específico, preservando controles de player, CAPTCHA e caixas de diálogo comuns.
- Filtro DOM incremental com filas e orçamento de trabalho; não observa alterações de estilo de cada frame de animação. CSS persistente, verificação de JSON reduzida e regras nativas pré-compiladas. A redução de trabalho foi validada em páginas de teste, não por medição de FPS num Fire Stick físico.

## Internet 1.5 — diagnóstico de reprodução e rede
- As listas comunitárias agora são guardadas separadamente: Multi NORMAL e Pop-Up Ads. A regra local e a lista específica de pop-ups têm prioridade. Uma requisição GET de mídia bem identificada (manifesto, segmento, vídeo/áudio) de domínio que consta **apenas** na lista geral pode passar se não tiver sinais de publicidade. Rotas, scripts, documentos, redirecionamentos, domínios publicitários explícitos e pop-ups continuam bloqueados. Essa compatibilidade pode permitir mídia publicitária não identificável em um domínio da lista geral; não é uma promessa de bloqueio total. A lista antiga combinada continua estrita até a atualização bem-sucedida das duas listas. Não há desbloqueio de DRM, paywall, CAPTCHA ou outras verificações.
- Permite contextos internos HTTPS blob, about:blank e about:srcdoc somente em subframes, não como navegação principal. Mantém TLS válido, bloqueio de arquivos e de esquemas externos.
- Escudo > Diagnóstico: mostra contadores locais, códigos de erro HTTP/rede, domínios bloqueados (sem URLs completas, parâmetros ou histórico), e estado dos vídeos acessíveis. Pode não ver os players em iframes de outra origem.
- Testar vídeo local: vídeo sintético sem som, criado para o app, com 12 segundos e suporte a HTTP Range em origem HTTPS interna. Permite separar problema de decodificação/controle do problema de conexão/origem. Consome aproximadamente 140 KB no APK.
- Teste real Chromium: mídia MP4 autoral via servidor HTTP de teste com Range, iframe de outra origem e MSE fragmentado, dois cliques confiáveis, avanço do relógio de mídia, tela cheia e filtro de anúncio sintético. Teste de instrumentação Android com tecla OK, dois OKs, cursor e Voltar quando runner disponibiliza KVM/emulador. Não substitui teste em Fire TV físico, nem verifica fontes de terceiros.

### 1.6.0
Revisão do player: manter aspecto original, ajustar vídeo real (em vez de ampliar iframe quando acessível), preservar tamanho do WebView durante tela cheia nativa, rolagem em frame e scans cosméticos limitados. Diagnóstico > Compatibilidade testa apenas a lista geral nesta sessão, mantendo regras locais e pop-up; restaura ao mudar de site. O limite de cache continua em 70 MiB; cookies não são removidos. A fonte de vídeo pode já conter recorte, e a reprodução de terceiros depende do servidor, DRM e WebView.
