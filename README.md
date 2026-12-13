# Carozerra 16bits

Launcher (tela inicial) para centrais multimídia Android, com:

- **Faixa Carozerra** no topo: as animações `.lkd` dos rádios dos anos 2000, nos modos um a um, aleatório ou fixo. Os clipes não vêm no APK: são baixados do repositório [youxufkhan/carozerra](https://github.com/youxufkhan/carozerra) ou importados de um pendrive/HD.
- **Carro do usuário** com imagem, nome e cor de destaque escolhidos nos Ajustes.
- **OBD2 em tempo real** (ELM327 Bluetooth clássico): velocidade, RPM, temperatura do motor, tensão da bateria, consumo em km/l, média da viagem e códigos de falha explicados em português.
- **Botões cristal**: Navegação, Telefone, Música, Rádio, Apps e Ajustes. Segure um botão para escolher o app dele.

## Consumo (km/l)

- Fluxo de combustível (L/h) = MAF (g/s) × 3600 ÷ (relação ar/combustível × densidade em g/L)
- Sem sensor MAF: MAF estimado por *speed-density* = (RPM ÷ 120) × (MAP × cilindrada × eficiência volumétrica) ÷ (287,05 × temperatura do ar em K)
- km/l = velocidade (km/h) ÷ fluxo (L/h)

| Combustível | Ar/combustível | Densidade |
|---|---|---|
| Gasolina comum (E27) | 13,1 | 757 g/L |
| Etanol hidratado | 8,4 | 809 g/L |
| Gasolina pura (E0) | 14,7 | 745 g/L |
| Diesel S10 | 14,5 | 840 g/L |

Estimativa com margem de cerca de 10%. Em motores diesel o valor tende a ficar acima do real.

## Build

O GitHub Actions compila a cada push (`.github/workflows/build.yml`) e publica o APK como artefato `carozerra-16bits-apk`. Android 5.0+.

O decodificador `.lkd` vem do projeto Carozerra (licença MIT, ver `LICENSE-carozerra`).
