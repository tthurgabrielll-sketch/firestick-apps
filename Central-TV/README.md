# Central da TV — ponte privada para Fire TV 4K
A Central da TV é um projeto independente, **não oficial da Amazon**. Ela não toma controle do microfone da Alexa, não bloqueia apps oficiais e não substitui a Amazon Bridge do SmartTube. A skill recebe o pedido quando invocada pelo nome, interpreta o destino e envia um comando estruturado à ponte. A ponte usa intents Android explícitos, nunca comandos shell nem cliques no launcher.

## Aplicativos compatíveis
- YouTube (SmartTube) **33.07-firetv.5** — reprodução/busca pelo fluxo interno do player.
- Internet **0.7.0** — abertura de favorito ou pesquisa local; reconhece "multinacionais" como Multicanais.
- SeeYou **0.4.0** — busca de canal; tenta abrir somente um resultado visível com o nome exato e pertencente ao site. Se ambíguo ou indisponível, mostra a busca para escolha manual. Não há API pública do site verificada; não se garante sintonização automática.
- Rádio permanece 0.6.0, fora da integração.

Todos os APKs de atualização devem ser assinados com a mesma chave da instalação anterior. Não desinstale versões antigas sem preservar preferências/dados que deseja manter. Se assinadas com chaves diferentes, o Android não aceita atualização direta.

## Arquitetura
Alexa Custom Skill pt-BR (conta Amazon desenvolvedor, modo teste privado) -> Lambda Alexa verificada pelo Skill ID -> DynamoDB (fila de um comando, expiração lógica de 45s) -> API Gateway HTTPS com token privado -> APK Central da TV (serviço foreground) -> intent explícito com pacote e função permitida. Rádio não é um destino permitido. A resposta da Alexa informa que o comando foi enfileirado, não que a reprodução começou.

### Pré-requisitos e implantação (não realizada automaticamente)
A AWS pode cobrar pelo uso, mesmo para uma skill privada: revise preços/free tier, orçamento e alertas antes de criar recursos. O APK consulta a cada 5 segundos enquanto conectado (até ~518.400 consultas em 30 dias continuamente ligado). Desconecte quando não usar. Não é necessário PC ligado após o setup. Não envie chaves ou tokens pelo GitHub/chat.
1. Acesse https://developer.amazon.com/alexa/console/ask na **mesma conta Amazon do Fire Stick**. Crie uma skill **Custom**, nome Central da TV, idioma Portuguese (BR), hospedagem provisionada por você. Copie o Skill ID. A proposta de nome de invocação é "central da tv"; valide no console. Se precisar trocar o nome, altere as frases de exemplo.
2. No JSON Editor do modelo de interação, cole `skill/pt-BR.json`, salve e compile o modelo. Deixe a skill privada no estágio Development.
3. Em uma conta AWS de sua propriedade, configure AWS CLI e AWS SAM CLI na região us-east-1. Confira permissões para CloudFormation/Lambda/API Gateway/DynamoDB/IAM e custos. No diretório Central-TV, execute `python3 backend/create-config.py` **localmente**. Guarde token e PIN em local privado, não os publique. O script também mostra os hashes.
4. Execute `sam build` e `sam deploy --guided --region us-east-1`. No assistente, use o SkillId real e os valores DeviceTokenHash e PairCodeHash gerados no passo anterior (apenas hashes). Autorize criação das funções IAM depois de revisar. Não use uma chave de acesso AWS dentro do APK.
5. Na aba Endpoint da skill, selecione AWS Lambda ARN e informe a saída AlexaEndpointArn. Salve. Em Test, habilite Development e teste a invocação. A instalação do APK sozinha não habilita a skill.
6. Instale Central-TV-0.1.0.apk e as três versões compatíveis. Abra Central da TV, confira os botões **Testar abertura local** e conceda abertura em segundo plano se o Fire OS oferecer a opção. No Fire OS 6/7 antigo esta autorização pode não ser necessária; versões Android 10+ podem exigir autorização de sobreposição. Sem ela, o APK pode exibir notificação que exigirá seleção manual. Não há garantia de abertura automática em todo Fire OS.
7. No APK, informe a saída BridgeEndpoint (HTTPS API Gateway, sem barra final) e o token privado de 32 caracteres; selecione Salvar e conectar. O estado deve mostrar "Conectada • aguardando vinculação".
8. Pressione o botão de voz do controle e diga "Peça à Central da TV para vincular código [PIN de oito dígitos]". Em caso de falha, confira a aba Test e o idioma. A vinculação só aceita uma conta Alexa; há limite de cinco erros de PIN. Para resetar, o proprietário deve apagar o item pk=central na tabela StateTable pela AWS, após desconectar o APK, e usar um novo código/hash na atualização do stack. Não é uma skill publicada.
9. Confirme o comando "Verifique a conexão usando Central da TV". Depois teste as frases abaixo. A ponte deve permanecer conectada; após reiniciar o Fire Stick, abra o APK e reconecte se necessário. Em Android 15+ há limites de duração para serviços foreground de sincronização; este projeto não promete operação ininterrupta.

## Frases propostas
- "Toque Zé Felipe no YouTube usando Central da TV."
- "Peça à Central da TV para pesquisar louvores no YouTube."
- "Abra o Multicanais no navegador Internet usando Central da TV."
- "Peça à Central da TV para pesquisar notícias na Internet."
- "Peça à Central da TV para abrir a Globo na TV."
- "Sintonize o canal Record HD no SeeYou usando Central da TV."
- "Abra o YouTube usando Central da TV."
Não precisamos cadastrar cada artista/canal: o slot AMAZON.SearchQuery aceita consultas abertas em português brasileiro. O nome da skill continua necessário, e o reconhecimento real depende da Alexa. Conteúdo deve estar disponível legalmente nos apps.

## Privacidade e limites
O token é enviado apenas via HTTPS, armazenado nas preferências privadas do APK (backup desabilitado) e conferido com hash no servidor; não é uma credencial AWS. O serviço Alexa não tem endpoint HTTP público: seu acionamento Lambda é restrito pelo Skill ID e conta vinculada. A API HTTPS aceita apenas o token e rotas /poll e /ack, tem throttling e não aceita shell, URI arbitrária ou pacote dinamicamente escolhido. O comando contém texto, não áudio. A fila armazena só o comando pendente; é removido ao confirmar, ao expirar e voltar a consultar, ou ao substituir por outro comando; sem conexão o registro expirado fica na tabela até a próxima consulta ou substituição. O último status diz se o intent foi encaminhado, não se o player abriu. O APK usa notificações persistentes e não coleta acessibilidade.
Para revogar: desconecte o APK, desabilite a skill, troque o token/hash e o código/hash ou exclua o stack AWS. Não exponha ADB à internet.

## Verificações
`python3 -m unittest discover -s tests -v` — roteamento, autenticação, isolamento de conta, expiração e confirmação usando DynamoDB simulado.
`node ../TV-SeeYou/tests/navigation-mock.js` — busca e correspondência exata simuladas.
`gradle --no-daemon :app:assembleRelease` — Android SDK 35, Gradle 8.9/JDK17.
GitHub Actions compila e assina candidatos antes de publicar. Implantação SAM real, validação do modelo Alexa, pareamento, abertura em segundo plano e reprodução no Fire Stick ainda pendentes.
