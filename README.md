# Fire Stick — quatro aplicativos atualizados

Os APKs serão publicados na página [Releases](https://github.com/tthurgabrielll-sketch/firestick-apps/releases) somente após a compilação e verificação de assinatura. Os builds são independentes, e as capturas de tela/teste real serão tratadas depois.
30/12/2026 • Código-fonte para a próxima compilação; repositório de código e compilação de APKs.

| App | Versão | Projeto |
|---|---|---|
| Internet | 0.5.0 | Radio-Internet/internet |
| Rádio | 0.5.0 | Radio-Internet/radio |
| TV (SeeYou) | 0.4.0 (código em revisão) | TV-SeeYou/tv |
| YouTube (SmartTube) | 33.07-firetv.3 | SmartTube/overlay (sobre a revisão upstream fixada) |

## Alterações
- Internet: sem toolbar fixa no topo enquanto navega; menu do controle dá acesso aos mesmos recursos. Retorno pelo histórico, fechamento de abas e saída só na tela inicial. Cache reutilizado, menos trabalho de UI durante navegação e recuperação de falhas da WebView. Proteção anterior preservada.
- TV: revisão 0.4.0 do menu original no topo, navegação D-pad separada por zonas, retorno com foco e rolagem, botão Voltar físico e busca/voz preservadas. A publicação depende de testes efetivos Android TV e assinatura compatível.
- Rádio: Portal FM 100,5 Corinto fixa; catálogo de até 100 estações, verifica recência, audita fontes no build, remove fontes confirmadas como indisponíveis e suspende por 24 h estações que falham repetidamente com conexão validada. Falhas temporárias/offline não são prova de estação desativada. Opção de rever estações suspensas no menu.
- YouTube: limiar inicial padrão de 1500 ms para 1000 ms, mantendo 5000 ms após rebuffer e modos de maior buffer. Sem alterar a seleção de qualidade ou codecs; velocidade efetiva depende de rede e hardware.
- Ícones: os quatro arquivos usados como banner no APK são 320×180 opacos; em Banners-Amazon há versões 1280×720 opacas, preenchidas de ponta a ponta. O launcher nativo de certos Fire TV pode impor margem cinza a apps instalados fora da loja mesmo com o arquivo correto; não há garantia de remover essa margem apenas por código.
- Voz: integração Android baseada em intents de busca/reprodução e links de app. Comandos recebidos nos apps são encaminhados em PT-BR. A tecla de Alexa é controlada pelo Fire OS; não é possível garantir que ela entregue comandos a um app instalado por fora da loja. SmartTube preserva a Amazon Bridge existente, quando compatível.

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
PASS: parser Java puro de voz (9 frases + correspondência de estação); testes de Shields (13); navegação JS em DOM simulado (11), incluindo barra inferior; verificação sintática de JS, 21 fontes Java e 4 manifests; banners opacos nas dimensões indicadas. A fixture Chromium está incluída para teste de layout real no próximo build.
PENDENTE: compilação Android SDK/Gradle, assinatura de APKs, instalação em Fire TV, teste de voz Alexa global, teste do site SeeYou real, medição do tempo de vídeo, auditoria ao vivo do rádio. O ambiente desta revisão não possui SDK Android, Gradle nem acesso direto às fontes. Não se inventaram resultados de rede. As estações inicialmente salvas são mantidas até auditoria ou falha real; não foi possível afirmar que todas as estações atuais tocam. Nenhuma promessa de 100% de bloqueio de anúncios ou ausência de travamentos.
## Próxima etapa
Consulte os READMEs de cada projeto. Radio-Internet e TV-SeeYou têm workflows de compilação disponíveis em .github/workflows; SmartTube usa overlay reproduzível sobre a revisão upstream fixada, com fonte completa preservada na Biblioteca. Versões anteriores foram preservadas na Biblioteca. Não inclua credenciais nem chaves no GitHub. Use a mesma chave da instalação anterior para atualizar sem perder dados. A consulta de atualizações do Rádio/Internet permanece desativada nesta revisão. Baixe APKs somente em Releases deste repositório. Os testes visuais e de reprodução serão feitos depois da compilação.


**TV 0.4.0 — revisão:** testes de DOM simulado aprovados; testes Android instrumentados, catálogo online no emulador, reprodução, voz e compilação/assinatura permanecem pendentes. Workflow independente: `.github/workflows/tv.yml`.
