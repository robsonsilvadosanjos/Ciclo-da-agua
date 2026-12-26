# Ciclo da Água

Aplicativo Android desenvolvido em **Kotlin** e **Jetpack Compose** para organizar lembretes diários de **ligar e desligar a água**, com histórico local, widget na tela inicial e atualizações via GitHub Releases.

## Funcionalidades principais

- **Lembretes diários personalizáveis:** horários independentes para manhã e fim de tarde, dias da semana configuráveis, títulos e mensagens (com alternância opcional A/B).
- **Alta confiabilidade:** agendamento com `AlarmManager`, reagendamento automático ao reiniciar ou mudar o fuso/hora (`BootReceiver`) e monitoramento em segundo plano com `WorkManager`.
- **Resumo de hoje e sequência:** acompanhamento diário rápido, modo viagem/pausa temporária e reforço opcional caso o aviso ainda não tenha sido confirmado.
- **Histórico e exportação CSV:** registro local com `Room`, filtros por período/conclusão, painel dos últimos 7 dias e compartilhamento em CSV (UTF-8 com BOM para abrir acentos corretamente no Excel).
- **Widget na tela inicial:** exibe o próximo horário, sequência de dias e botões rápidos para confirmar.
- **Atualizador integrado:** consulta a última versão publicada em GitHub Releases, verifica integridade (ZIP/APK e SHA-256 quando disponível) e abre o instalador do Android.
- **Estilos de cores:** suporte aos temas *Pôr do sol*, *Oceano* e *Floresta* (claro e escuro).

## Tecnologias utilizadas

- **Linguagem:** Kotlin
- **Interface:** Jetpack Compose + Material Design 3
- **Persistência local:** Room (histórico) e SharedPreferences (configurações)
- **Tarefas em segundo plano:** AlarmManager + WorkManager
- **Testes unitários:** JUnit + Robolectric

## Como compilar

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

O APK de depuração é gerado em `app/build/outputs/apk/debug/app-debug.apk`.
