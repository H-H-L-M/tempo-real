# Tempo R$ — apoio para motoristas

Tempo R$ é um aplicativo para Android que ajuda motoristas a avaliar ofertas de corrida, acompanhar ganhos e metas e consultar um histórico local. O Copiloto lê as ofertas visíveis no Uber Driver e no 99 Motorista e apresenta uma análise para apoiar a decisão do motorista.

## Recursos

- **Copiloto de ofertas:** monitora somente os aplicativos selecionados, lê o texto acessível e usa reconhecimento de texto na tela quando necessário. Pode mostrar alertas locais por notificação e voz.
- **Análise da oferta:** apresenta valor, distância e tempo, incluindo o deslocamento até a coleta, e estima R$/km, R$/h e custo do veículo com base nas configurações.
- **Cartão e atalho flutuante:** permite ajustar aparência, métricas e tempo de exibição; o botão flutuante é opcional.
- **Cálculo de ganhos:** permite avaliar viagens e comparar resultados com parâmetros e metas pessoais.
- **Metas e histórico:** acompanha progresso diário, semanal e mensal e mantém um histórico consultável no aparelho.
- **Câmera Secreta:** gravação de vídeo sem áudio, iniciada pelo motorista. O Android mostra uma notificação durante a gravação; os vídeos são salvos na pasta de vídeos do aparelho, em `Movies/Tempo R$`.
- **Simulador:** o módulo `simulator` oferece ofertas fictícias para experimentar o leitor sem depender de uma corrida real.

## Como funciona o Copiloto

1. Ative o Copiloto no painel do Tempo R$.
2. Permita as notificações do aplicativo.
3. Em **Configurações do Android → Acessibilidade**, ative **Aviso de ofertas do Tempo R$**.
4. Escolha quais aplicativos de motorista serão monitorados e ajuste os alertas.
5. Mantenha o Uber Driver ou o 99 Motorista aberto para que o Copiloto avalie uma oferta visível.

O Copiloto apenas lê a tela e exibe informações: não toca nos controles do aplicativo de motorista e não aceita nem recusa corridas. O reconhecimento é aproximado e pode falhar se esses aplicativos mudarem suas telas.

## Privacidade e armazenamento

O reconhecimento do texto e o OCR acontecem no aparelho. Histórico, metas e preferências ficam no armazenamento local do app. A captura de tela da oferta é opcional e só é salva quando ativada nas configurações. Os vídeos gravados ficam no dispositivo, na pasta `Movies/Tempo R$`.

O serviço de acessibilidade é necessário para ler as ofertas exibidas nos aplicativos escolhidos. A precisão depende do conteúdo visível e das mudanças feitas pelos aplicativos de motorista.

## Requisitos

- Android 8.0 (API 26) ou posterior.
- APK configurado para `arm64-v8a`.
- Para compilar: JDK 17+, Android SDK Platform 35 e Gradle 8.9 ou posterior.

## Compilar

Com o Gradle instalado, execute na raiz do projeto:

```shell
gradle assembleDebug
```

O APK de depuração será criado em `app/build/outputs/apk/debug/app-debug.apk`.

## Estrutura

```text
.
├── app/       Aplicativo Android Tempo Real
├── simulator/ Simulador de ofertas para teste manual
└── docs/      Notas e referências do projeto
```
