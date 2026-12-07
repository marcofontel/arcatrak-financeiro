package org.arcatrak.financeiro.payment.bradesco;

import org.arcatrak.financeiro.model.Cobranca;
import org.arcatrak.financeiro.payment.BoletoEmitido;
import org.arcatrak.financeiro.payment.PaymentProviderPort;

/**
 * Fase 2 -- Bradesco (developers.bradesco.com.br, "Plataforma Bradesco
 * Developers" / integracao conhecida no mercado como "Boleto Hibrido").
 *
 * Este e o provider com MENOS informacao publica confirmada dos tres --
 * o portal oficial bloqueia acesso nao autenticado ate pra sua propria
 * documentacao (robots/paywall), entao o levantamento de 2026 se apoiou
 * so em integradores/ERPs que ja homologaram (Fortes Tecnologia, Tecnospeed,
 * SysOpRS, Tecgesco, IXC), sem confirmar nada com fonte primaria do banco.
 *
 * CONFIRMADO (por multiplos integradores independentes, nao pelo banco):
 * autenticacao via Client ID + Client Secret (gerados no portal) MAIS um
 * certificado digital (.cer/.crt/.pem, validade 4 meses a 3 anos, emitido
 * por CA reconhecida em producao); ambientes sandbox e producao separados
 * (aprovacao de credencial em producao pode levar ate 48h); exige
 * convenio de cobranca previo (codigo de cedente de 9 digitos) registrado
 * com o gerente da conta Bradesco PJ.
 *
 * NAO CONFIRMADO / SINAL DE ALERTA: nao ha URL publica confirmada pro
 * token endpoint OAuth2 nem pros paths de registro/consulta/baixa --
 * por isso nenhum metodo aqui tenta chamar rede, so documenta o que se
 * sabe. Um integrador (Fortes Tecnologia) afirma textualmente que "via API
 * Bradesco so realizamos a emissao de boletos" -- ou seja, a BAIXA/
 * confirmacao de pagamento nessa integracao pode depender de arquivo de
 * retorno bancario (CNAB) importado manualmente, nao de um endpoint de API.
 * Isso precisa ser confirmado formalmente ao abrir conta no portal antes
 * de decidir se este provider consegue cobrir consultarStatus/cancelarBoleto
 * via API ou se vai exigir tambem um parser de retorno CNAB em paralelo.
 */
public class BradescoPaymentProvider implements PaymentProviderPort {

    private final String clientId;
    private final String clientSecret;
    private final String certPath;
    private final String certPassword;
    private final String baseUrl;
    private final String convenio;

    public BradescoPaymentProvider(
            String clientId, String clientSecret, String certPath, String certPassword,
            String baseUrl, String convenio) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.certPath = certPath;
        this.certPassword = certPassword;
        this.baseUrl = baseUrl;
        this.convenio = convenio;
    }

    @Override
    public BoletoEmitido emitirBoleto(Cobranca cobranca) {
        throw new UnsupportedOperationException(
                "Bradesco: nem o token endpoint nem o path de registro de boleto estao confirmados "
                        + "em fonte publica -- e preciso abrir conta em developers.bradesco.com.br "
                        + "(convenio " + (convenio.isBlank() ? "<nao configurado>" : convenio)
                        + ") pra obter a documentacao tecnica real antes de implementar isto.");
    }

    @Override
    public String consultarStatus(String nossoNumero) {
        throw new UnsupportedOperationException(
                "Bradesco: endpoint de consulta nao confirmado -- ver nota da classe sobre a "
                        + "possibilidade de a baixa depender de arquivo de retorno CNAB, nao de API.");
    }

    @Override
    public void cancelarBoleto(String nossoNumero) {
        throw new UnsupportedOperationException(
                "Bradesco: um integrador relata que a API so cobre emissao, nao cancelamento/baixa -- "
                        + "confirmar formalmente com o banco antes de assumir que isto e possivel via API.");
    }
}
