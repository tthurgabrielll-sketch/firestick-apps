# Ao Vivo — Navegador Voz 2.5.0 (reconstrução experimental)

Projeto Android para TV, a partir do APK Navegador Voz 2.3 fornecido pelo usuário. O código-fonte foi recuperado e ajustado; não é o projeto original exato. Distribuição autorizada pelo usuário.

## Alterações

- Identidade visual original Ao Vivo: bola de futebol, ícone quadrado e banner de TV 16:9.
- 12 cartões de navegação (incluindo pesquisa) e 1 cartão para incluir atalhos. Os novos endereços são Fute Plus, Stream Verde, BRFlix LAT e BRFlix Online. Atalhos são editáveis, removíveis, reordenáveis e persistentes, com limite de 100 atalhos; favicons capturados na visita.
- Filtro de domínios com cache, lista suplementar HTTPS configurável (domínios, hosts e sintaxe básica ||host^), atualização ao iniciar quando configurada e vencida; filtros cosméticos por MutationObserver, sem a antiga alteração global de JSON.parse; pausa de filtragem por site.
- D-pad, foco e rolagem, botão Voltar, tela cheia, cursor, diagnóstico e meta de cache de 70 MB sem limpeza de cookies.

## Melhorias da 2.4.1

- Aceleração por hardware habilitada. Sem limite artificial de resolução; o player/site, bitrate, codecs, aparelho e conexão definem a qualidade. Menu Vídeo e alta resolução mostra resolução de vídeo HTML5 acessível e quadros descartados; ajuste de proporção contain sob comando explícito, sem esticar. Não força qualidade, não altera manifesta ou fluxo de mídia.
- Watchdog de progresso da página (25 s sem avanço), aviso de buffering persistente e opção explícita de recarregar. Não recarrega o vídeo automaticamente. Probes limitados, suspensos fora do primeiro plano; recuperação de renderizador volta à tela inicial.
- Tela cheia imersiva e cursor recalculado quando a tela muda. Navegação interna entre subdomínios dos quatro destinos, sem autorizar outros domínios nem desativar filtros. Cache automático adiado se a janela está ativa fora da home, para não interromper reprodução.
- Teste com Chromium de desktop reproduziu dois vídeos VP9 sintéticos de 1920×1080 e 3840×2160, validou detecção de resolução e ajuste de proporção. Não é teste do Fire Stick nem dos sites indicados.

## Melhorias da 2.4.2 — Central independente

- MENU do controle remoto → Central de atualizações. Consulta automática diária ao chegar à home, não durante a reprodução. Consulta manual sempre disponível. Verifica metadados HTTPS na branch navegador-voz-engenharia, permite somente o caminho versionado esperado, exige SHA-256, tamanho, package ID, assinatura e código de versão crescente; recusa downgrades. Download em cache privado, temporário apagado, entrega ao instalador por ContentProvider não exportado, somente leitura e URI concedida. O Android pede confirmação; a permissão de fontes desconhecidas pode ser necessária. O botão Abrir do instalador inicia a versão nova; reinício automático não é garantido pelo Fire OS.
- A instalação sobre 2.4.1 conserva os dados porque pacote e certificado são os mesmos. A beta original tem outro pacote/certificado.
- Testes JVM da política de atualização (hash, pacote, certificado, tamanho, canal, caminho, versão e downgrade). Compilação e assinatura conferidas. Fluxo real de instalação pelo Fire TV não testado fisicamente.

## Melhorias da 2.4.3

- Automação isolada por domínio: no BRFlix LAT, pula introdução, fecha ofertas, seleciona “Continuar assim mesmo” e o botão gratuito “Continuar com anúncios” quando disponível. Não aciona patrocinador, compra, login ou desbloqueio.
- BRFlix TV: seleciona “Não mostrar hoje” e “Continuar para o BRFLIX TV”; reduz desfoques e animações decorativas, adia imagens distantes quando ainda não carregadas. A qualidade do vídeo continua sob controle do player.
- Stream Verde: fecha o widget flutuante e avisos reconhecidos se oferecerem um botão de fechamento. Avisos sem opção de fechar e controles de acesso permanecem.
- Diagnóstico no MENU inclui tempo de resposta (rede + servidor), DOM, carga, número de avisos fechados e imagens adiadas. Não mede a hospedagem isoladamente nem modifica servidores de terceiros.
- Páginas reais inspecionadas visualmente e por DOM; testes de automação executados em fixtures locais Chromium. A reprodução real e o Fire TV físico não foram testados. Os sites podem alterar seus controles.

## Melhorias da 2.4.4

- Barra Google acima da grade: botão OK abre o teclado nativo, busca ou endereço. Não há cartão de pesquisa/lupa nem Twitch.
- Ordem padrão: Multicanais HD, Multicanais IM, FuteMAX, Fute Plus, BRFlix LAT, BRFlix Online, YouTube, PobreFlix, SeeYou (https://seeyou.tube/), Stream Verde; botão de novo atalho separado.
- Migração única dos atalhos já gravados remove os cartões padrão Google e Twitch, reordena os conhecidos, acrescenta SeeYou e preserva personalizados (até o limite de 100).
- Testes Chromium verificam ordem, navegação D-pad até a barra e volta, ativação, atalhos editáveis e layout 1080p, 720p e celular. O Fire TV físico não foi testado.
- Restante das proteções e meta de 70 MB preservados.

## 2.4.5

- Validação mais rápida das listas internas. Comparação em JVM de desktop com os 154.267 registros da 2.4.4 produziu resultados idênticos.
- Menos buscas repetidas na página, sondagem de vídeo a cada 10 s, processamento de imagens do BRFlix TV em uma passagem. Mantém atalho e filtros do YouTube.
- Stream Verde fecha o widget e oculta a sobreposição específica do gato identificada por texto e posição, mesmo sem X. Testado com exemplos locais. Não modifica permissões ou assinaturas.
- Cada OK produz um toque completo. Dois toques no vídeo HTML5 acessível em até 450 ms solicitam tela cheia. Players externos ou com controles sobrepostos dependem do site.
- Testes em Chromium com vídeo sintético 1080p e 4K. Sem teste físico no Fire TV.

## Compilação

JDK 17, Android SDK 35, Gradle 8.9:
```sh
gradle --no-daemon :app:assembleDebug
```
A versão entregue foi compilada manualmente com javac, D8 e apktool, reaproveitando DEX de dependências e recursos do APK original. A compilação completa por Gradle não foi concluída no ambiente; o código Java recompilou com sucesso. A assinatura de teste é separada da original.
Pacote: br.navegador.voz.recuperado, versionCode 250, minSdk 24, targetSdk 34.
Atualiza somente a reconstrução 2.3, 2.4.0 2.4.1, 2.4.2 2.4.3 ou 2.4.4 assinada com a mesma chave; não substitui automaticamente o beta original.

## Validação e limites

- Compilação Java e geração DEX concluídas. Assinatura APK v2/v3 verificada; ZIP e alinhamento válidos. Metadados de lançamento TV confirmados.
- Testes offline de Chromium: 13 cartões, foco inicial, D-pad, rolagem, links novos, nomes escapados, contador e tamanho 1080p. Teste de banner publicitário simulado, conteúdo preservado e injeção duplicada prevenida.
- Não foi testado em Fire TV físico, nem foram abertas transmissões ou conferidos login e players reais. Não há VPN; não se garante bloqueio universal, nem funcionamento dos sites. Listas extras não suportam toda a gramática ABP.
- Canal próprio de atualização no GitHub; não depende da Central do A Cabo. Não inclua chave privada no código-fonte.

Testes: `CHROME_PATH=/caminho/chrome-headless-shell python tests/test_assets.py` (Python e Playwright).

Teste de reprodução: `CHROME_PATH=/caminho/chrome-headless-shell python tests/test_playback.py` (FFmpeg, Python e Playwright).

Teste específico: `CHROME_PATH=/caminho/chrome-headless-shell python tests/test_site_ui.py`.

## 2.4.8
Ícone, nome e banner explícitos na atividade principal e entradas separadas de TV e celular. Zoom de página em 75% nos sites, ajustável no MENU. A página inicial permanece no tamanho original. Em tela cheia padrão o zoom é restaurado. Avisos BRFlix processados no próximo quadro e imagens avaliadas durante tempo ocioso. Verificação do APK final com python tests/test_launcher.py /caminho/aapt2 /caminho/app.apk. Sem teste físico em Fire TV.
SeeYou ocupa a posição do YouTube na tela inicial. A migração é aplicada uma única vez. O aplicativo YouTube separado permanece intacto.

## 2.4.8
Ícones PNG com cinco densidades e opção 16:9 específica para TV. Banner 320×180. A regra do Stream Verde reconhece o aviso Poxa Vida com texto dividido entre elementos, em diálogos ou com inserção atrasada. Testes com simulações locais e inspeção dos recursos compilados. Sem confirmação no aparelho físico ou no aviso real.

## 2.4.9
A limpeza automática do cache ocorre na tela inicial com pelo menos 70 MB de cache. Mantém a limpeza manual. Normalização de endereços com caminho rápido para ASCII e cache de classificação por domínio. Limita consultas do filtro visual, evita sondagens de mídia durante carga e reduz buscas repetidas no Stream Verde. Mantém zoom padrão de 75%. Testes locais de interface, mídia sintética e processamento, sem medições no Fire Stick ou servidores reais.

## 2.5.0
No Pobre Flix, o zoom mínimo de 100% evita que o catálogo fique encolhido à esquerda. Os demais sites mantêm a preferência salva. Teste local com página simulada em 1280×720 e 1920×1080. Ainda sem validação no Fire TV físico.
