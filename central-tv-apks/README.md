# Central de atualizações do Fire TV

| Aplicativo | Onde abrir | Branch do repositório público |
|---|---|---|
| SeeYou Web TV | Menu → Atualizações | seeyou-web-tv-v1 |
| A Cabo | Central → Atualizar agora | a-cabo |
| YouTube (SmartTube) | Configurações → Atualizar | youtube-central-tv |

Em **GitHub**, informe o principal e, se desejar, uma reserva no formato `conta/repositorio`. Selecione **Salvar e verificar**. **Restaurar** preenche os dados originais e limpa a reserva. Salve para confirmar. Cada app guarda sua configuração. Para fechar a central do A Cabo, use Voltar.

Para usar outra conta, copie as branches acima e os arquivos de atualização para um repositório público de confiança. Recrie também as Releases e os anexos com os mesmos nomes. Um fork sem os anexos pode falhar. Para o A Cabo, copie também `central/channels.json`. Se o principal estiver online e informar que a versão é a mesma, a reserva não será consultada. Uma falha geral do GitHub pode afetar os dois.

## Publicar uma versão após a assinatura

1. Use a chave original de cada app para assinar o APK de produção. Mantenha a chave privada fora do Git. Para o YouTube use a variante universal estável. Confirme que o APK anterior é o arquivo de confiança já distribuído.
2. Com Python 3, apksigner e aapt2 disponíveis, execute na raiz do projeto, substituindo BRANCH pelo nome da tabela e indicando uma pasta nova.

```sh
python3 central-tv-apks/preparar.py BRANCH anterior.apk novo-assinado.apk saida
```

3. O script compara o pacote, o código de versão e os certificados e gera o SHA-256. Ele só cria arquivos locais. Para o A Cabo, publique os dois arquivos de `saida/apk/` juntos em `apk/` na branch a-cabo. Para os demais, crie uma Release com a tag indicada antes da barra em `asset`, anexe o APK gerado e confira o download público. Só depois publique `saida/tv-update.json` na raiz da branch correspondente. Repita a publicação na reserva.
4. Na TV, confira a atualização e confirme a instalação no sistema. Se o Fire OS solicitar autorização, permita a instalação para o aplicativo de origem e volte à central. Uma instalação antiga sem atualizador compatível pode precisar de uma primeira instalação manual.

Nunca publique chaves, senhas ou APKs de depuração como atualização. Se o certificado anterior estiver indisponível, preserve a versão instalada até recuperar a chave.

## Navegador Voz (beta)

Na versão A Cabo 2.5.1 ou posterior com este código, abra Central → Navegador Voz • Beta. O botão consulta o manifesto no canal `navegador-voz-beta`, compara a versão instalada e verifica tamanho, SHA-256, pacote e certificado antes de abrir o instalador Android. O APK de testes não substitui Internet estável. A atualização do A Cabo deve ser compilada, assinada com a chave original e publicada antes de este botão aparecer em instalações existentes.

- [APK original do Navegador Voz](https://raw.githubusercontent.com/tthurgabrielll-sketch/firestick-apps/navegador-voz-beta/apk/Navegador-Voz.apk)
- [Manifesto de atualizações](https://raw.githubusercontent.com/tthurgabrielll-sketch/firestick-apps/navegador-voz-beta/tv-update.json)
