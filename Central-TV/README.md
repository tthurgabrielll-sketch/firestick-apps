# Central da TV — ponte privada para Fire TV 4K
A Central da TV é um projeto independente, **não oficial da Amazon**. Ela não toma controle do microfone da Alexa, não bloqueia apps oficiais e não substitui a Amazon Bridge do SmartTube. A skill recebe o pedido quando invocada pelo nome, interpreta o destino e envia um comando estruturado à ponte. A ponte usa intents Android explícitos, nunca comandos shell nem cliques no launcher.

## Aplicativos compatíveis
- YouTube (SmartTube) **33.07-firetv.5** — reprodução/busca pelo fluxo interno do player.
- Internet **0.7.0** — abertura de favorito ou pesquisa local; reconhece "multinacionais" como Multicanais.
- SeeYou **0.4.0** — busca de canal; tenta abrir somente um resultado visível com o nome exato e pertencente ao site. Se ambíguo ou indisponível, mostra a busca para escolha manual. Não há API pública do site verificada; não se garante sintonização automática.
- Rádio permanece 0.6.0, fora da integração.

Todos os APKs de atualização devem ser assinados com a mesma chave da instalação anterior. Não desinstale versões antigas sem preservar preferências/dados que deseja manter. Se assinadas com chaves diferentes, o Android não aceita atualização direta.

## Arquitetura
Alexa Custom Skill pt-BR (conta Amazon desenvolvedor, modo teste privado) -> relay HTTPS privado (Render Free ou AWS opcional) -> APK Central da TV (serviço foreground) -> intent explícito com pacote e função permitida. A resposta da Alexa informa que o comando foi enfileirado, não que a reprodução começou. A opção recomendada não precisa de AWS, banco de dados, assinatura paga ou computador ligado após a configuração.

## Implantação gratuita — Render Free, sem cartão (recomendada)
**Ainda não implantada.** Crie apenas um Web Service **Free** em um workspace Hobby, sem cadastrar meio de pagamento. Se o serviço pedir cartão ou upgrade, interrompa. O plano atual oferece 750 horas gratuitas por mês e aplica suspensão aos limites gratuitos sem meio de pagamento; termos podem mudar. Serviço ocioso dorme após 15 minutos e pode demorar cerca de um minuto para retornar. O Render pode reiniciar a instância e descartar dados em memória. Não use serviços pagos nem ping artificial para mantê-lo ligado. Consulte https://render.com/docs/free e https://render.com/docs/build-pipeline.

1. Na mesma conta Amazon do Fire Stick, crie a skill **Custom**, Português (BR), Central da TV, hospedagem provisionada por você, em https://developer.amazon.com/alexa/console/ask. Copie o Skill ID. No JSON Editor, cole `skill/pt-BR.json`, salve e compile. Valide o nome de invocação, mantenha Development privado.
2. Execute `python3 backend/create-config.py` na sua máquina, no diretório Central-TV. Guarde o token de 32 caracteres e código de oito dígitos privadamente. Não publique os segredos nem os envie por chat.
3. Em https://dashboard.render.com/ crie **um único Web Service** conectado ao seu GitHub, repositório firestick-apps, branch main. Escolha Python, Root Directory `Central-TV`, plano Free, sem cartão. Desative auto deploy se desejar controlar os rebuilds.
   - Build Command: `pip install -r free-relay/requirements.txt && openssl version`
   - Start Command: `gunicorn --chdir free-relay --workers 1 --threads 4 --bind 0.0.0.0:$PORT 'server:create_app()'`
   - Environment: `SKILL_ID` com o ID real da skill; `DEVICE_TOKEN_HASH` e `PAIR_CODE_HASH` com os hashes (não os segredos) gerados no passo 2. **Não** adicione ALEXA_OWNER_HASH ainda. O relay exige um único worker, pois a fila fica em memória. Não crie banco de dados.
4. Após o deploy, copie o endereço HTTPS `https://NOME.onrender.com`. No console Alexa, Endpoint > HTTPS: use esse endereço com `/alexa` e selecione certificado de autoridade confiável (não self-signed). Habilite o teste Development. Não é necessário publicar.
5. Instale o APK Central-TV **0.1.1** e os três APKs compatíveis. Teste os botões locais, conceda permissão de abertura em segundo plano se disponível e informe o endereço HTTPS **sem /alexa** e o token privado, Salvar e conectar. Aguarde "Conectada • aguardando vinculação".
6. Diga "Peça à Central da TV para vincular código [oito dígitos]". Após o vínculo, **nos logs privados do Render** aparecerá uma linha com `ALEXA_OWNER_HASH=...`. Copie só o hash e inclua-o como Environment Variable no serviço; remova `PAIR_CODE_HASH` e salve. Isso reinicia a instância, mas preserva a vinculação na configuração privada em reinícios posteriores. Sem esse passo o pareamento pode ser perdido. Para trocar a conta, gere novo PIN/hash e remova o hash antigo; não re-use PIN.
7. Aguarde a reconexão do Fire Stick e diga "Verifique a conexão usando Central da TV". Teste os outros comandos. Se o serviço estiver dormindo, abra a Central, aguarde a reconexão e repita. Não há cobrança criada pelo repositório.

O endpoint valida a assinatura RSA SHA-256 da Alexa sobre o corpo original, certificado obtido exclusivamente do caminho HTTPS oficial da Amazon, cadeia de confiança do sistema, validade, SAN, timestamp de ±150 s e Skill ID. Após pareamento, aceita só a identidade vinculada. O APK usa token privado; fila volátil tem validade de 45 s, e reinícios podem descartar comandos. Não há áudio armazenado. Apenas o hash da identidade é emitido nos logs privados na primeira vinculação, para configuração durável. O teste real com Alexa e Render é necessário antes de considerar a integração pronta.

### Alternativa AWS (opcional; **não recomendada se deseja evitar cobranças**)


#### Pré-requisitos e implantação AWS (não realizada automaticamente)
A AWS pode cobrar pelo uso, mesmo para uma skill privada: revise preços/free tier, orçamento e alertas antes de criar recursos. O APK consulta a cada 5 segundos enquanto conectado (até ~518.400 consultas em 30 dias continuamente ligado). Desconecte quando não usar. Não é necessário PC ligado após o setup. Não envie chaves ou tokens pelo GitHub/chat.
1. Acesse https://developer.amazon.com/alexa/console/ask na **mesma conta Amazon do Fire Stick**. Crie uma skill **Custom**, nome Central da TV, idioma Portuguese (BR), hospedagem provisionada por você. Copie o Skill ID. A proposta de nome de invocação é "central da tv"; valide no console. Se precisar trocar o nome, altere as frases de exemplo.
2. No JSON Editor do modelo de interação, cole `skill/pt-BR.json`, salve e compile o modelo. Deixe a skill privada no estágio Development.
3. Em uma conta AWS de sua propriedade, configure AWS CLI e AWS SAM CLI na região us-east-1. Confira permissões para CloudFormation/Lambda/API Gateway/DynamoDB/IAM e custos. No diretório Central-TV, execute `python3 backend/create-config.py` **localmente**. Guarde token e PIN em local privado, não os publique. O script também mostra os hashes.
4. Execute `sam build` e `sam deploy --guided --region us-east-1`. No assistente, use o SkillId real e os valores DeviceTokenHash e PairCodeHash gerados no passo anterior (apenas hashes). Autorize criação das funções IAM depois de revisar. Não use uma chave de acesso AWS dentro do APK.
5. Na aba Endpoint da skill, selecione AWS Lambda ARN e informe a saída AlexaEndpointArn. Salve. Em Test, habilite Development e teste a invocação. A instalação do APK sozinha não habilita a skill.
6. Instale Central-TV-0.1.1.apk e as três versões compatíveis. Abra Central da TV, confira os botões **Testar abertura local** e conceda abertura em segundo plano se o Fire OS oferecer a opção. No Fire OS 6/7 antigo esta autorização pode não ser necessária; versões Android 10+ podem exigir autorização de sobreposição. Sem ela, o APK pode exibir notificação que exigirá seleção manual. Não há garantia de abertura automática em todo Fire OS.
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
O token é enviado apenas via HTTPS, armazenado nas preferências privadas do APK (backup desabilitado) e conferido com hash no servidor; não é uma credencial AWS. O endpoint /alexa no perfil Render valida assinatura, identidade, tempo e conta vinculada; no perfil AWS o acionamento Lambda é restrito pelo Skill ID. Os endpoints /poll e /ack exigem token; não aceitam shell, URI arbitrária ou pacote dinamicamente escolhido. O comando contém texto, não áudio. A fila armazena só o comando pendente; é removido ao confirmar, ao expirar e voltar a consultar, ou ao substituir por outro comando; sem conexão o registro expirado fica na tabela até a próxima consulta ou substituição. O último status diz se o intent foi encaminhado, não se o player abriu. O APK usa notificações persistentes e não coleta acessibilidade.
Para revogar: desconecte o APK, desabilite a skill, troque os segredos/hashes ou exclua o serviço Render (ou stack AWS, se usado). Não exponha ADB à internet.

## Verificações
`python3 -m unittest discover -s tests -v` — roteamento, autenticação, isolamento de conta, expiração e confirmação usando DynamoDB simulado e relay gratuito em memória; teste criptográfico local com CA de teste, validação de host, rejeição de assinatura alterada e identidade.
`node ../TV-SeeYou/tests/navigation-mock.js` — busca e correspondência exata simuladas.
`gradle --no-daemon :app:assembleRelease` — Android SDK 35, Gradle 8.9/JDK17.
GitHub Actions compila e assina candidatos antes de publicar. Implantação Render (ou SAM), validação do modelo Alexa, pareamento real, abertura em segundo plano e reprodução no Fire Stick ainda pendentes.
