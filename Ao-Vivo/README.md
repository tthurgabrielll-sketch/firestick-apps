# Ao Vivo 2.4.0 • Fire TV e Android TV

Projeto Android recuperado do Navegador Voz 2.3.0-beta, código 230. A referência no GitHub está na revisão [2c15587](https://github.com/tthurgabrielll-sketch/firestick-apps/commit/2c1558744bba1e677329f8739e16d3cdba59e7ff). O projeto de produção desta entrega corresponde à revisão [38d389b](https://github.com/tthurgabrielll-sketch/firestick-apps/commit/38d389be6009ec4960d1cf0a473b2abb2aaceac2). A versão mantém a Activity, os controles, a tela inicial e os assets do navegador. O Gradle foi recuperado a partir dos metadados do APK. O diretório não contém a chave privada.

## Instalação

[Baixar o APK 2.4.0 para o Downloader](https://github.com/tthurgabrielll-sketch/firestick-apps/releases/download/central-ao-vivo-240/Ao-Vivo-240.apk) • [Conferir a versão e o SHA-256](https://github.com/tthurgabrielll-sketch/firestick-apps/blob/ao-vivo/tv-update.json)

O APK de produção usa o pacote br.navegador.voz.recuperado, versão 2.4.0, código 240. Use o instalador do sistema e confira a origem. Uma instalação com esse mesmo pacote e certificado e um código anterior pode receber a atualização. A beta original br.navegador.voz.beta23 fica separada. Mantenha-a instalada se ainda precisar de seus favoritos, cookies ou sessões. A migração automática de dados entre esses dois pacotes não está disponível. O alvo mínimo é a API 24. O aplicativo depende do WebView e de um Fire OS compatível com aplicativos Android.

## Uso no controle remoto

- No início, use as setas para escolher o site e OK para abrir. Abaixo da grade fica o botão + Adicionar atalho. Em Menu > Editar atalhos, use página atual, editar, mover, remover ou restaurar.
- Google, YouTube, Twitch, PobreFlix, Multicanais HD, Multicanais IM e FuteMAX vêm do APK recebido. Os destinos não foram validados. Use apenas transmissões e serviços autorizados.
- Na web, mova o cursor com as setas. Segurar acelera e alcançar uma borda faz a página rolar. Em formulários, experimente Menu > Navegação por foco ou cursor. Voltar sai da tela cheia, fecha diálogos ou volta na navegação. Sem histórico, retorna ao início.
- Um toque em Menu mostra as opções ou um desvio retido. Segurar abre a manutenção do cache. A meta padrão é 110 MB, ajustável em Armazenamento. A limpeza de cache não apaga automaticamente cookies, preferências ou favoritos.
- Em Menu > Diagnóstico, veja o WebView, o heap Java, o armazenamento, as listas e os bloqueios recentes. Em Listas, escolha uma assinatura complementar por vez. Os contadores são da sessão e não registram todas as alterações cosméticas.
- A pesquisa aceita comandos em português pelo intent SEARCH quando o sistema o fornece. Exemplos incluem “abrir YouTube”, “abrir favorito” seguido do domínio, “pesquisar futebol” e “pausar”. Os controles de transporte dependem da MediaSession e do player. Não há escuta contínua de microfone.
- O gerenciador de downloads usa a pasta Downloads para itens comuns. A retomada automática depende do Android e do servidor. No mesmo domínio HTTPS, a opção Com login usa a sessão somente para o endereço original, sem redirecionamento, e grava no aplicativo. Downloads reservados precisam do app aberto. O modo privado recusa downloads e exige WebView com MULTI_PROFILE.
- O código verifica a assinatura de um APK de terceiros e mostra o certificado e o hash sob demanda. Compare-os com uma referência confiável antes de instalar. O hash fornecido por um site não garante que ele seja confiável.

## Compilação

Use JDK 17, SDK Android 35, Build Tools 35.0.0 e Gradle 8.9. O Android Gradle Plugin é 8.7.3. O repositório do Google e o Maven Central são necessários para resolver dependências. Não há Gradle Wrapper neste projeto.

```sh
bash tests/check.sh
gradle --no-daemon :app:assembleRelease
gradle --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
```

O Gradle produz app/build/outputs/apk/release/app-release-unsigned.apk. O APK assinado é entregue separadamente. Para uma atualização, preserve o código do pacote, aumente a versão no Gradle e em CentralUpdater e use a mesma assinatura local. Nenhuma chave ou senha deve ir para o controle de versão.

Os testes Java usam JDK e Node.js. A simulação da página inicial usa Python, Playwright e Google Chrome ou Chromium. Defina CHROMIUM com o caminho do navegador e execute `python3 tests/ui.py`. A instrumentação exige um aparelho Android de teste ou emulador limpo. Rode `gradle :app:connectedDebugAndroidTest` ou utilize o roteiro em qa/android.sh. O pacote de teste recebe o sufixo .teste.

## Atualizações e licença das listas

A verificação em segundo plano consulta o manifesto do canal ao-vivo na abertura do app, até uma vez a cada seis horas após consulta bem-sucedida. A raiz da branch ao-vivo contém o manifesto tv-update.json. A cópia em central/tv-update.json documenta o APK desta entrega. A publicação usa uma release versionada no GitHub. O fluxo verifica o pacote já assinado e não tem acesso à chave privada. O aplicativo valida canal, certificado, pacote, versão, SHA-256 e tamanho. Nenhuma versão anterior é desinstalada na falha. A confirmação da instalação e a opção de reabrir pertencem ao sistema. O assinador compartilhado dos demais apps da Central não foi alterado.

O índice básico mantém integralmente os arquivos lista.txt e bloqueados.txt do APK 230, sem novos direitos de distribuição presumidos. As listas opcionais são baixadas dos respectivos projetos mediante escolha. São usados apenas domínios, linhas hosts simples e os formatos de domínio incondicional e exceção correspondentes. O app não executa scriptlets externos. Nenhuma lista externa extra foi incluída neste pacote.

- [EasyList e EasyPrivacy, The EasyList authors](https://easylist.to/pages/licence.html)
- [AdGuard Filters, regras de servidores](https://github.com/AdguardTeam/AdguardFilters)
- [uBlock Origin, uAssets](https://github.com/uBlockOrigin/uAssets)
- [Integração oficial MediaSession no Fire TV](https://developer.amazon.com/docs/fire-tv/mediasession-api-integration)
- [Requisitos de atualização de aplicativos Android](https://developer.android.com/google/play/app-updates)
- [WebView e perfis do AndroidX](https://developer.android.com/reference/androidx/webkit/WebViewCompat)
- [Limitações de autorização em navegadores incorporados](https://developers.google.com/identity/protocols/oauth2/web-server#authorization-errors)

Veja docs/DIAGNOSTICO.md, docs/TESTES.md e CHANGELOG.md para a cobertura e as limitações.

