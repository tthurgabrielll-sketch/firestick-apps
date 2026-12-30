# TV — SeeYou 0.4.0 (revisão de código, não APK publicado)

Atualização do projeto existente, mantendo o identificador `com.firetv.tv`, a
WebView original de `https://seeyou.tube/`, o catálogo online, a busca e os
intents de voz. Não cria catálogo, menu adicional ou reprodução própria.

## Alterações
- Aproveita o menu existente: se estiver inferior, reposiciona para o topo;
  se já estiver superior, mantém. Não clona elementos nem seus handlers.
- Oculta o controle de interface com rótulos inequívocos de Voltar/Back. O
  botão físico trata tela cheia, diálogo, ações de Voltar do site e histórico.
  Na raiz, não encerra o app; Home do Fire TV continua disponível.
- D-pad vertical prioriza a coluna/painel; horizontal permite deslocamento
  entre itens e categorias. A navegação de catálogo não entrega teclas de
  limite ao foco nativo da WebView. Menu curto focaliza o menu, e Menu longo
  preserva a voz. Para baixo a partir do menu retoma o último item de conteúdo.
- Realce branco/azul sem aumentar a caixa do elemento; mantém zoom de texto
  115%, melhora rótulos de menu e não desativa cache/rotação de WebView.
- Guarda foco e rolagem do documento e dos painéis no sessionStorage da
  WebView, por entrada de histórico. Limita o armazenamento às 30 últimas.
- Oculta o menu durante fullscreen via DOM e view nativa do WebChromeClient.
- Suporta controles semânticos de formulários, categorias, links, botões,
  elementos com tabindex e onclick. Controles não semânticos do site que
  não exponham atributos clicáveis ainda precisam de validação específica.
- Mantém a integração de busca/voz e a política de WebView/Safe Browsing. O
  site pode alterar o DOM a qualquer momento.

## Verificações nesta revisão
| Verificação | Resultado |
| --- | --- |
| Sintaxe JavaScript (Node) | PASS |
| Regressão lógica com 17 asserções de DOM sintético | PASS |
| Inspeção pública do SeeYou no Chrome desktop | Menu original superior observado; não é teste de Android |
| Fixture WebView em emulador Android TV | Preparada, não executada |
| Navegação D-pad no catálogo online em emulador Android TV | Preparada, não executada |
| Reprodução real, voz, retorno após reprodução em Fire TV | Pendente |
| Compilação/assinatura APK | Pendente |
| Release GitHub | Pendente |

A conexão do GitHub foi restabelecida na conta correta. A primeira execução do Actions aprovou a regressão JavaScript e a instalação do SDK, mas falhou antes de iniciar os testes Android: o emulador não foi reconhecido pelo ADB dentro do prazo. A segunda tentativa inclui diagnóstico de aceleração, seleção de imagem Android TV e verificação de boot. Não há APK 0.4.0 aprovado ou publicado.

## Testar e publicar
O workflow manual `.github/workflows/tv.yml` é exclusivo do aplicativo TV.
Ele instala Android TV API 30, executa testes instrumentados no aplicativo
debug com teclas Android reais (não só chamadas JS): deslocamento nos painéis,
menu, direção, seleção, ocultação de Voltar, fullscreen sintético, retorno de
foco/rolagem, busca e smoke test do site online. Depois dos testes, compila
um APK release não assinado. Em execução manual da main, gera também o
artefato `tv-signed-candidate` quando a chave e o certificado anterior
forem compatíveis; o candidato está separado da release pública. O relatório e logs são
salvos separadamente.

Executar primeiro com os dois parâmetros desmarcados. Examinar os resultados, baixar o candidato assinado (mantendo a versão anterior
instalável) e testar a reprodução real de fonte autorizada, o retorno de vídeo, as
categorias/canais/filmes/séries, as listas longas, diálogos e a voz no Fire TV
ou Android TV. Testar também resolução 720p/1080p e fontes, sem garantir que
todos os dispositivos tenham o mesmo WebView. Só então executar com
`publish` e `playback_and_voice_checked` verdadeiros na main.

A publicação depende da mesma chave usada na 0.3.0, pelos segredos
`FIRETV_KEYSTORE_BASE64`, `FIRETV_ALIAS`, `FIRETV_STOREPASS` e
`FIRETV_KEYPASS`. O workflow compara a impressão SHA-256 da assinatura da
release anterior antes de publicar. Sem a chave original, não publique como
atualização instalável por cima: pode ser necessário desinstalar e perder dados.
Não envie segredos em chat ou no código.

O endereço previsto, **somente após publicação verificada**, será:
https://github.com/tthurgabrielll-sketch/firestick-apps/releases/download/tv-v0.4.0/TV-0.4.0.apk

## Testes locais (quando o SDK estiver disponível)
SDK 35, build-tools 35.0.0, JDK 17 e Gradle 8.9.
```sh
node --check tv/assets/navigation.js
node tests/navigation-mock.js
gradle --no-daemon :tv:connectedDebugAndroidTest
gradle --no-daemon :tv:assembleRelease
# Somente com a chave original configurada:
bash tools/sign.sh tv/build/outputs/apk/release/tv-release-unsigned.apk dist/TV-0.4.0.apk
```

Não confunda build, teste de lógica ou fixture sintética com validação da
navegação real. Não publique se os testes Android ou o catálogo online
falharem.

### Compatibilidade recente
O teste real Android TV identificou `crypto.randomUUID is not a function` na inicialização do site. A revisão acrescenta um UUID v4 compatível exclusivamente via `crypto.getRandomValues`, sem desativar TLS, proteção de rede ou autenticação, e um fallback restrito ao bootstrap JavaScript público em WebViews antigos. A aprovação exige novo teste real do catálogo; não se declara compatibilidade antes do resultado.
