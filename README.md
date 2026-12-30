# Fire Stick — aplicativos e Central da TV

Os APKs serão publicados na página [Releases](https://github.com/tthurgabrielll-sketch/firestick-apps/releases) somente após a compilação e verificação de assinatura. Os builds são independentes, e as capturas de tela/teste real serão tratadas depois.
30/12/2026 • Código-fonte para a próxima compilação; repositório de código e compilação de APKs.

| App | Versão | Projeto |
|---|---|---|
| Internet | 0.8.0 | Radio-Internet/internet |
| Rádio | 0.6.0 | Radio-Internet/radio |
| TV (SeeYou) | 0.5.0 | TV-SeeYou/tv |
| YouTube (SmartTube) | 33.07-firetv.6 | SmartTube/overlay (sobre a revisão upstream fixada) |
| Central da TV Bridge | 0.1.0 | Central-TV |

## Alterações
- Internet: sem toolbar fixa no topo enquanto navega; menu do controle dá acesso aos mesmos recursos. Retorno pelo histórico, fechamento de abas e saída só na tela inicial. Cache reutilizado, menos trabalho de UI durante navegação e recuperação de falhas da WebView. Proteção anterior preservada.
- TV: sem controle extra sobre o SeeYou; foco direcional na barra existente, seleção, categorias, rolagem, fonte mais legível, busca pelos controles existentes, reaproveitamento de cache e elementos, recuperação de WebView. Menu curto focaliza barra; longo abre busca quando disponível.
- Rádio: Portal FM 100,5 Corinto fixa; catálogo de até 100 estações, verifica recência, audita fontes no build, remove fontes confirmadas como indisponíveis e suspende por 24 h estações que falham repetidamente com conexão validada. Falhas temporárias/offline não são prova de estação desativada. Opção de rever estações suspensas no menu.
- YouTube: limiar inicial padrão de 1500 ms para 1000 ms, mantendo 5000 ms após rebuffer e modos de maior buffer. Sem alterar a seleção de qualidade ou codecs; velocidade efetiva depende de rede e hardware.
- Ícones: os quatro arquivos usados como banner no APK são 320×180 opacos; em Banners-Amazon há versões 1280×720 opacas, preenchidas de ponta a ponta. O launcher nativo de certos Fire TV pode impor margem cinza a apps instalados fora da loja mesmo com o arquivo correto; não há garantia de remover essa margem apenas por código.
- Voz: integração Android baseada em intents de busca/reprodução e links de app. Comandos recebidos nos apps são encaminhados em PT-BR. A tecla de Alexa é controlada pelo Fire OS; não é possível garantir que ela entregue comandos a um app instalado por fora da loja. SmartTube preserva a Amazon Bridge existente, quando compatível.

## Integração nativa Alexa (Rádio, Internet e YouTube)
- Os três manifests solicitam `com.amazon.permission.media.session.voicecommandcontrol`, conforme [documentação Fire TV](https://developer.amazon.com/docs/fire-tv/mediasession-api-integration).
- Rádio: MediaSession do serviço em primeiro plano anuncia tocar/pausar/parar e estação anterior/próxima; a tela acompanha o estado do serviço. Não anuncia avanço/retrocesso em transmissões ao vivo.
- Internet: nova sessão Android controla HTMLMediaElement diretamente (play/pause/seek); monitora a página visível, inclui frames de mesma origem e desativa a sessão ao sair da tela. Não simula cliques nos players. Frames de outras origens e players não acessíveis não são garantidos; autoplay pode exigir interação inicial.
- YouTube: usa a sessão existente do SmartTube/ExoPlayer, mantendo-a ativa no Fire TV mesmo com notificações desativadas. Preserva o fluxo de pesquisa e Amazon Bridge.
- O Rádio permanece na versão 0.6.0, sem alteração de código nesta revisão.
- Controles da reprodução em curso são diferentes de abrir um app pelo nome ou buscar conteúdo globalmente: o reconhecimento desses comandos continua dependente do Fire OS/Appstore. Teste físico com Alexa pendente.

## Central da TV — skill privada e bridge
A Central da TV (quinto APK no repositório, além dos três destinos e do Rádio independente) recebe comandos por HTTPS autenticado e usa intents explícitos para SmartTube, Internet e SeeYou. Exige implantação do relay AWS em conta própria, cadastro da skill Custom pt-BR e vinculação no Fire Stick. A Alexa continua realizando a resolução do nome da skill; não é um interceptador da voz do sistema. O rádio não é destino da Central e seu código foi preservado.
Consulte [Central-TV/README.md](Central-TV/README.md) para configuração, frases, privacidade, custo potencial e limitações. Nenhum recurso AWS foi criado automaticamente. O aplicativo pode exigir autorização do Fire OS para abertura em segundo plano; teste físico e validação da skill pendentes. O SeeYou tenta abrir resultado de canal visível, único e exatamente correspondente; caso contrário oferece busca para seleção manual.

## Comandos implementados no roteador
- “Alexa, abra o YouTube” → SmartTube.
- “Toque O sol já nasceu no YouTube” → solicitação de busca e reprodução.
- “Abra louvor” / “Abra louvor no YouTube” → SmartTube, pesquisa de louvor.
- “Abra a Internet” → navegador.
- “Abra Multicanais na Internet” (inclusive reconhecimento “multinacionais”) → favorito já configurado pelo usuário.
- “Abra a TV” → SeeYou.
- “Abra Portal FM Corinto” → Rádio; sintoniza a estação encontrada.
- “Procure [canal] na TV” → busca existente do site, se disponível.
A lista de comandos refere-se ao reconhecimento e ao destino de intents, não à entrega garantida pelo Alexa. Outros nomes reconhecidos são pesquisados pelo app de destino. O usuário deve utilizar fontes de conteúdo autorizadas.

## Estado das verificações
PASS (revisão anterior): parser Java puro de voz (9 frases + correspondência de estação); testes de Shields (13); navegação JS em DOM simulado (11), incluindo barra inferior; verificação sintática de JS, 21 fontes Java e 4 manifests; banners opacos nas dimensões indicadas. A fixture Chromium está incluída para teste de layout real no próximo build.
PASS (revisão Alexa): teste simulado do controle HTMLMediaElement, sintaxe JavaScript e XML dos três manifests.
PENDENTE: compilação Android SDK/Gradle, assinatura de APKs, instalação em Fire TV, teste de voz Alexa global, teste do site SeeYou real, medição do tempo de vídeo, auditoria ao vivo do rádio. O ambiente desta revisão não possui SDK Android, Gradle nem acesso direto às fontes. Não se inventaram resultados de rede. As estações inicialmente salvas são mantidas até auditoria ou falha real; não foi possível afirmar que todas as estações atuais tocam. Nenhuma promessa de 100% de bloqueio de anúncios ou ausência de travamentos.
## Próxima etapa
Consulte os READMEs de cada projeto. Radio-Internet e TV-SeeYou têm workflows de compilação disponíveis em .github/workflows; SmartTube usa overlay reproduzível sobre a revisão upstream fixada, com fonte completa preservada na Biblioteca. Versões anteriores foram preservadas na Biblioteca. Não inclua credenciais nem chaves no GitHub. Use a mesma chave da instalação anterior para atualizar sem perder dados. A consulta de atualizações do Rádio/Internet permanece desativada nesta revisão. Baixe APKs somente em Releases deste repositório. Os testes visuais e de reprodução serão feitos depois da compilação.



## Estabilidade dos três apps
SmartTube tenta os serviços de voz Android disponíveis, com fallback para busca por teclado; o Fire OS pode reservar o microfone do controle à Alexa. Internet incorpora lista local de domínios e bloqueio de popups/redirecionamentos com confirmação para mudança de site. SeeYou preserva as prateleiras e o foco na barra e em diálogos, não dispara clique nativo se o alvo desaparecer e exibe recuperação de erro. Testes no aparelho continuam necessários. Rádio e Central sem alterações.
