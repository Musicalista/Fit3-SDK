# Fit3-SDK

O **Fit3 Unificado** é um aplicativo complementar para o Samsung Galaxy Fit3. Compatível com Android 8.0 ou superior, ele reúne ferramentas para mapas offline, testes Bluetooth, atualização de firmware e gerenciamento de aplicativos do relógio.

| Aba | O que faz |
| --- | --- |
| **Maps** | Seleciona uma área no mapa, exporta um arquivo offline `.f3m` e permite enviá-lo a um relógio compatível. |
| **Cast** | Mede a taxa de transferência Bluetooth LE entre o celular e o relógio com o Cast Probe. O receptor fornecido é destinado ao firmware `R390XXU0AZA3` com um Application Hub compatível. |
| **Flash** | Verifica, transfere e instala pacotes de firmware compatíveis e inclui as ferramentas originais do NuttX. |
| **Apps** | Lista, instala e remove aplicativos `.f3x` pelo Application Hub. |

## Código-fonte e versão 1.5

O projeto está na pasta `fit3-unificado/` da branch de mesmo nome. A versão 1.5 disponibiliza o código-fonte em ZIP e TAR.GZ. Para obter o APK instalável, siga as instruções de compilação. [Código-fonte](https://github.com/Musicalista/Fit3-SDK/tree/fit3-unificado/fit3-unificado) · [Release 1.5](https://github.com/Musicalista/Fit3-SDK/releases/tag/fit3-unificado-v1.5)

## Compilação

Você precisa de um JDK, Python 3.8+, Android SDK Platform 34, Android SDK Build Tools 34, Apktool e um keystore local. O script de compilação usa os seguintes APKs como entrada:

- `fit3maps-1.1.apk`
- `fit3flash-1.1.0.apk`
- `fit3-apps-v0.1 _1_.apk`

O guia do aplicativo explica como configurar as ferramentas, gerar e assinar o APK e instalar o Cast Probe no relógio. [Guia de compilação e configuração](https://github.com/Musicalista/Fit3-SDK/blob/fit3-unificado/fit3-unificado/README.md)
