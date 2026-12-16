# Tempo R$

App Android para acompanhar ofertas e avaliar viagens. O painel organiza o Copiloto, o cálculo de ganhos e a gravação de vídeo iniciada pelo motorista. O cálculo inclui a distância e o tempo até a coleta, custo configurável por quilômetro, metas e histórico local. O serviço de acessibilidade pode monitorar Uber Driver e 99 Motorista selecionados e publicar alertas locais. A leitura e o OCR são processados no aparelho; a captura de oferta é opcional e controlada nos ajustes.

Para ativar os avisos, habilite o Copiloto no painel, conceda permissão de notificações e ative “Aviso de ofertas do Tempo R$” em Configurações do Android → Acessibilidade. O botão “Testar notificação” verifica os avisos. O serviço não toca na tela nem aceita/recusa ofertas. A identificação é aproximada e pode falhar quando os apps de motorista mudam suas telas. O histórico e as preferências ficam no armazenamento local do app.

## Build

Requer JDK 17+, Android SDK Platform 35 e Gradle 8.9+. Depois de instalar o Gradle, rode `gradle assembleDebug` neste diretório. O APK de depuração será gerado em `app/build/outputs/apk/debug/app-debug.apk`.
