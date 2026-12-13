package io.github.diogowillian.c16.obd

/** Plain-Portuguese meaning of common generic (SAE) trouble codes. */
object Dtc {

    private val known = mapOf(
        "P0100" to "Sensor de fluxo de ar (MAF): falha no circuito",
        "P0101" to "Sensor de fluxo de ar (MAF): leitura fora da faixa",
        "P0102" to "Sensor de fluxo de ar (MAF): sinal baixo",
        "P0103" to "Sensor de fluxo de ar (MAF): sinal alto",
        "P0105" to "Sensor de pressão do coletor (MAP): falha no circuito",
        "P0106" to "Sensor de pressão do coletor (MAP): leitura fora da faixa",
        "P0107" to "Sensor de pressão do coletor (MAP): sinal baixo",
        "P0108" to "Sensor de pressão do coletor (MAP): sinal alto",
        "P0110" to "Sensor de temperatura do ar: falha no circuito",
        "P0112" to "Sensor de temperatura do ar: sinal baixo",
        "P0113" to "Sensor de temperatura do ar: sinal alto",
        "P0115" to "Sensor de temperatura do motor: falha no circuito",
        "P0117" to "Sensor de temperatura do motor: sinal baixo",
        "P0118" to "Sensor de temperatura do motor: sinal alto",
        "P0120" to "Sensor de posição da borboleta (TPS): falha no circuito",
        "P0121" to "Sensor de posição da borboleta (TPS): leitura incoerente",
        "P0122" to "Sensor de posição da borboleta (TPS): sinal baixo",
        "P0123" to "Sensor de posição da borboleta (TPS): sinal alto",
        "P0128" to "Motor demora a aquecer (possível válvula termostática)",
        "P0130" to "Sonda lambda (antes do catalisador): falha no circuito",
        "P0131" to "Sonda lambda (antes do catalisador): tensão baixa",
        "P0132" to "Sonda lambda (antes do catalisador): tensão alta",
        "P0133" to "Sonda lambda (antes do catalisador): resposta lenta",
        "P0134" to "Sonda lambda (antes do catalisador): sem atividade",
        "P0135" to "Sonda lambda (antes do catalisador): aquecedor com defeito",
        "P0136" to "Sonda lambda (depois do catalisador): falha no circuito",
        "P0141" to "Sonda lambda (depois do catalisador): aquecedor com defeito",
        "P0171" to "Mistura pobre (muito ar ou pouco combustível)",
        "P0172" to "Mistura rica (pouco ar ou muito combustível)",
        "P0201" to "Bico injetor do cilindro 1: falha no circuito",
        "P0202" to "Bico injetor do cilindro 2: falha no circuito",
        "P0203" to "Bico injetor do cilindro 3: falha no circuito",
        "P0204" to "Bico injetor do cilindro 4: falha no circuito",
        "P0230" to "Bomba de combustível: falha no circuito",
        "P0300" to "Falha de ignição em vários cilindros",
        "P0301" to "Falha de ignição no cilindro 1",
        "P0302" to "Falha de ignição no cilindro 2",
        "P0303" to "Falha de ignição no cilindro 3",
        "P0304" to "Falha de ignição no cilindro 4",
        "P0325" to "Sensor de detonação: falha no circuito",
        "P0335" to "Sensor de rotação (virabrequim): falha no circuito",
        "P0340" to "Sensor de fase (comando de válvulas): falha no circuito",
        "P0351" to "Bobina de ignição 1: falha no circuito",
        "P0352" to "Bobina de ignição 2: falha no circuito",
        "P0400" to "Recirculação de gases (EGR): falha",
        "P0420" to "Catalisador com eficiência abaixo do limite",
        "P0440" to "Sistema de vapores do tanque (EVAP): falha",
        "P0443" to "Válvula do cânister: falha no circuito",
        "P0455" to "Vazamento grande no sistema EVAP (tampa do tanque?)",
        "P0500" to "Sensor de velocidade do veículo: falha",
        "P0505" to "Controle da marcha lenta: falha",
        "P0506" to "Marcha lenta abaixo do esperado",
        "P0507" to "Marcha lenta acima do esperado",
        "P0560" to "Tensão do sistema (bateria/alternador) fora da faixa",
        "P0562" to "Tensão do sistema baixa",
        "P0563" to "Tensão do sistema alta",
        "P0600" to "Falha de comunicação interna da central do motor",
        "P0605" to "Erro de memória da central do motor",
        "P0700" to "Câmbio automático: falha registrada na central do câmbio",
    )

    private val systems = mapOf(
        'P' to "Motor e câmbio",
        'C' to "Chassi (freios, suspensão, direção)",
        'B' to "Carroceria (airbag, conforto)",
        'U' to "Rede de comunicação entre módulos",
    )

    fun describe(code: String): String =
        known[code] ?: buildString {
            append(systems[code.firstOrNull()] ?: "Sistema desconhecido")
            append(if (code.getOrNull(1) == '0') ": código genérico" else ": código específico da montadora")
            append(" — consulte um mecânico ou o manual")
        }
}
