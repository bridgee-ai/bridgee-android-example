# Exemplo Android — Bridgee SDK 3.0.0

Aplicativo Java mínimo que usa a versão **publicada no Maven Central**: `ai.bridgee:bridgee-android-sdk:3.0.0`. Demonstra `firstOpenWithConsent`, decisões de consentimento, preservação da atribuição nativa Google e o provider Firebase. Não pede nome, e-mail ou telefone e não emite `first_open` manualmente.

## 1. Compilar e testar sem credenciais

Pré-requisitos: **JDK 17**, Android SDK Platform **34** e Build Tools **34.0.0**. Use Android Studio Koala ou posterior com o Gradle JDK configurado para 17. O app suporta Android 5.0 / API 21 ou posterior. O projeto fixa AGP 8.5.2 e o wrapper Gradle **8.7 estável**, com checksum da distribuição.

```bash
git clone https://github.com/bridgee-ai/bridgee-android-example.git
cd bridgee-android-example
# Configure JAVA_HOME para o seu JDK 17 e ANDROID_HOME para o Android SDK.
# Alternativa ao ANDROID_HOME: sdk.dir no local.properties criado pelo Android Studio.
./gradlew clean assembleDebug testDebugUnitTest lintDebug
```

No Windows, use `gradlew.bat`. Instale SDK 34 / Build Tools 34.0.0 pelo SDK Manager; na linha de comando, com as licenças Android aceitas:

```bash
sdkmanager 'platforms;android-34' 'build-tools;34.0.0'
```

Não é necessário criar `google-services.json` nem ter uma conta Bridgee para compilar e executar a simulação inicial. APK: `app/build/outputs/apk/debug/app-debug.apk`. Para instalar em um emulador/dispositivo conectado:

```bash
./gradlew installDebug
```

Abra **Bridgee SDK 3.0.0**. O resultado esperado é:

1. Toque em **Test attribution** sem consentimento: nenhum pedido é enviado; a tela informa que o consentimento é necessário.
2. Marque **Allow attribution and analytics for this test** e teste: o SDK real retorna **`dry_run`**. Isso valida a integração local; não confirma uma campanha ou entrega ao Firebase.
3. Marque também **Preserve native Google attribution**: retorna **`native_google_preserved`**, sem match Bridgee.
4. Desmarque o consentimento e repita: a nova tentativa é bloqueada.

Os testes Robolectric executam esses caminhos contra a dependência pública, incluindo recriação da Activity e validação da configuração. Os relatórios ficam em `app/build/reports/tests/testDebugUnitTest/` e `app/build/reports/lint-results-debug.html`.

## 2. Testar uma atribuição real no seu projeto

A simulação inicial não precisa de configuração. Para uma jornada real, use um projeto/tenant de teste autorizado e seu próprio Firebase:

1. No [console Bridgee](https://bridgeeme.com/pt/login/), abra **Uso e pacote**, ative Installs e obtenha as credenciais SDK do projeto. Cadastro e BlinkLinks gratuitos não exigem SDK. Não use token de produtor/backend no aplicativo.
2. Copie `bridgee.properties.example` para `bridgee.properties` na raiz. Preencha `tenantId` e `tenantKey` com credenciais do ambiente de teste e altere `dryRun=false`. Esse arquivo é ignorado pelo Git; não compartilhe o APK que o contém.
3. No [Firebase Console](https://console.firebase.google.com/), cadastre o app Android `ai.bridgee.androidexampleapp`, baixe seu arquivo válido e coloque-o em **`app/google-services.json`**. O arquivo também é ignorado pelo Git. Para outro package name, ajuste `applicationId`, `namespace` e a configuração Firebase de forma consistente.
4. Sincronize e reconstrua: `./gradlew clean assembleDebug`. O plugin Google Services só é aplicado quando esse arquivo existe. Um arquivo ausente permite a simulação; um arquivo inválido deve ser corrigido, não substituído por um placeholder.
5. Execute, conceda apenas o consentimento aplicável e confira que a tela mostra **Live mode**. Não marque preservação Google para o teste de match Bridgee; use essa opção separadamente para verificar a política de origem nativa.

Os valores de `bridgee.properties` são incorporados ao app por `BuildConfig`. Isso evita credenciais no código versionado, mas **não transforma chaves mobile em segredos**. Use credenciais SDK de escopo mínimo, revogáveis e separadas por ambiente; nunca credenciais administrativas.

Para testar o caminho de build com Firebase sem dados de cliente, `python3 tools/write_test_firebase.py` gera um arquivo **sintético, não funcional**. Ele não substitui o Firebase real nem valida entrega de eventos e se recusa a sobrescrever um arquivo existente. Remova esse arquivo sintético antes de colocar sua configuração real. A CI usa esse procedimento apenas para verificar o plugin.

## 3. Copiar a integração para seu aplicativo

Em `settings.gradle`, mescle os repositórios:

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Em `app/build.gradle`:

```groovy
dependencies {
    implementation 'ai.bridgee:bridgee-android-sdk:3.0.0'
}
```

O provider implementa `AnalyticsProvider.logEvent(String, Bundle)` e `setUserProperty(String, String)`, encaminhando ao Firebase somente quando a coleta estiver autorizada. Veja o código compilável completo em [MainActivity.java](app/src/main/java/ai/bridgee/androidexampleapp/MainActivity.java) e os defaults de coleta desativada em [AndroidManifest.xml](app/src/main/AndroidManifest.xml).

```java
import ai.bridgee.android.sdk.BridgeeSDK;
import ai.bridgee.android.sdk.MatchBundle;
import ai.bridgee.android.sdk.MatchResponse;
import ai.bridgee.android.sdk.ResponseCallback;

// context, provider, tenantId e tenantKey vêm do seu app/projeto.
// true: simulação offline. false: jornada real no ambiente autorizado.
BridgeeSDK sdk = BridgeeSDK.create(context.getApplicationContext(), provider,
        tenantId, tenantKey, true);
sdk.firstOpenWithConsent(new MatchBundle(), consentGranted,
        preserveNativeGoogleAttribution, new ResponseCallback<MatchResponse>() {
    @Override public void ok(MatchResponse response) {
        // Verifique getMatchState() ANTES de tratar os campos UTM.
        // Atualize a UI na thread principal; não registre chaves ou payloads.
    }
    @Override public void error(Exception error) {
        // Consentimento negado, timeout e falha de configuração não são matches.
    }
});
```

`BridgeeSDK.create` evita que o singleton retenha um provider associado a uma Activity antiga. Se usar `getInstance`, mantenha o provider no escopo da Application. `MatchBundle` vazio é intencional: não coloque PII em links ou analytics. O SDK gerencia o identificador persistente da instalação e a deduplicação da entrega por tenant; evite chamadas concorrentes e defina retentativas e a política de reinstalação do seu produto.

### Estados e consentimento

| Resultado | Significado |
| --- | --- |
| Erro `attribution_consent_required` | Sem consentimento: nenhuma chamada de match. |
| `native_google_preserved` | Preserva a origem Google; nenhuma chamada de match Bridgee. |
| `dry_run` | No SDK 3.0.0, nenhuma chamada de match ou entrega pelo provider; UTMs vazias. |
| `resolved` | Há resposta de atribuição; leia `getUtmSource()`, `getUtmMedium()` e `getUtmCampaign()`. |
| `unmatched` | Sem campanha elegível; não invente origem atribuída. |
| Erro de rede/configuração | Trate a falha sem travar a interface ou confirmar atribuição. |

O Firebase é responsável por **`first_open` nativo**. A Bridgee entrega `campaign_details` e propriedades `install_source`, `install_medium`, `install_campaign` somente quando aplicável. Não emita `first_open` nem `custom_first_open` para simular uma instalação.

Este exemplo inicia a coleta Firebase desativada, decide `ANALYTICS_STORAGE` a partir do consentimento e mantém `AD_STORAGE` negado. A checkbox demonstra a integração; no seu produto, use a decisão do seu mecanismo de consentimento e a política regional. Revogação bloqueia futuras tentativas e desativa o provider; não desfaz uma chamada já enviada.

## 4. Homologar a jornada de instalação

Build, simulação e testes locais **não comprovam uma instalação atribuída**. Para homologar:

- Use um aparelho, um app distribuído por uma trilha Google Play e um BlinkLink aprovado com UTMs de teste: clique → Play Store → instalação → Play Install Referrer → primeira abertura. Instalar o APK diretamente não reproduz esse caminho.
- Com `dryRun=false`, ambiente de teste e consentimento autorizado, confira o estado `resolved` e as UTMs esperadas. Ausência de match também é um resultado válido quando não há clique elegível.
- Confira `campaign_details` e `install_*` no Firebase DebugView. Para ativar DebugView no seu dispositivo: `adb shell setprop debug.firebase.analytics.app ai.bridgee.androidexampleapp`; ao concluir, desative com `adb shell setprop debug.firebase.analytics.app .none.`.
- Reabra/reinicie o aplicativo e confirme que não há entrega ou consumo duplicado. Teste separadamente consentimento negado/revogado, origem Google preservada, ausência de match e falha de rede.

Não use credenciais de produção para esse teste: atribuições reais podem consumir o saldo do projeto. Este repositório não cria automaticamente App Links, associações de domínio ou uma trilha Play; siga o [guia de implementação](https://bridgeeme.com/pt/docs/implementation.html#android-sdk-3) para seu produto.

## Diagnóstico

- **Versão Java/Gradle incompatível:** confirme `java -version` (17) e `./gradlew --version` (8.7). Use o wrapper versionado, sem migrar para Gradle 9.
- **SDK não encontrado:** configure `ANDROID_HOME` ou `sdk.dir` e instale Platform 34 / Build Tools 34.0.0.
- **Firebase config inválida:** baixe o JSON do app correto no Firebase Console. O plugin verifica o package name durante o build.
- **Só aparece `dry_run`:** a simulação é o padrão. Configure o projeto de teste e reconstrua com `dryRun=false` para um match real.
- **Credenciais/configuração necessárias:** preencha os dois valores de teste e adicione o Firebase real. O exemplo bloqueia chamadas reais com a configuração inicial.
- **Sem UTMs:** confira consentimento, a opção Google, o estado da resposta e a jornada Play. DebugView valida analytics, não substitui o diagnóstico do clique/referrer/match.

## Referências

- [SDK Android oficial](https://github.com/bridgee-ai/bridgee-android-sdk)
- [Artefatos 3.0.0 no Maven Central](https://repo.maven.apache.org/maven2/ai/bridgee/bridgee-android-sdk/3.0.0/)
- [Implementação Bridgee](https://bridgeeme.com/pt/docs/implementation.html#android-sdk-3)
- [Configurar Firebase no Android](https://firebase.google.com/docs/android/setup)
