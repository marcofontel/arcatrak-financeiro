#!/usr/bin/env bash
# Popula o arcatrak-financeiro com dados fictícios, pelas rotas reais da API,
# pra dar pra ver a estrutura dos endpoints com dados de verdade.
# Rodar com o serviço no ar (./gradlew run em outro terminal).
set -e

BASE="http://localhost:8081/api/financeiro"

extract_id() {
  python3 -c 'import sys,json; print(json.load(sys.stdin)["id"])'
}

hoje=$(date +%F)
vigencia_inicio=$(date -v-60d +%F)
vencido_18d=$(date -v-18d +%F)
pago_venc=$(date -v-20d +%F)
pago_em=$(date -v-18d +%F)
futuro_10d=$(date -v+10d +%F)

echo "== cli_1 / vei_1 -- em dia, cobrança já paga =="
c1=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId":"cli_1","veiculoId":"vei_1","empresaId":"emp_1",
  "valor":149.90,"diaVencimento":10,"vigenciaInicio":"'"$vigencia_inicio"'"
}')
echo "$c1"
c1_id=$(echo "$c1" | extract_id)

ch1=$(curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d '{
  "contratoId":'"$c1_id"',"competencia":"2026-08",
  "valor":149.90,"vencimento":"'"$pago_venc"'"
}')
echo "$ch1"
ch1_id=$(echo "$ch1" | extract_id)

curl -s -X POST "$BASE/pagamentos" -H "Content-Type: application/json" -d '{
  "cobrancaId":'"$ch1_id"',"valorPago":149.90,
  "dataPagamento":"'"$pago_em"'","forma":"manual"
}'
echo -e "\n"

echo "== cli_1 / vei_2 -- MESMO CLIENTE, segundo veículo, inadimplente =="
c2=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId":"cli_1","veiculoId":"vei_2","empresaId":"emp_1",
  "valor":189.90,"diaVencimento":10,"vigenciaInicio":"'"$vigencia_inicio"'"
}')
echo "$c2"
c2_id=$(echo "$c2" | extract_id)

curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d '{
  "contratoId":'"$c2_id"',"competencia":"2026-08",
  "valor":189.90,"vencimento":"'"$vencido_18d"'"
}'
echo -e "\n(sem pagamento -- de propósito, pra simular atraso)\n"

echo "== cli_2 / vei_3 -- cobrança em aberto, dentro do prazo =="
c3=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId":"cli_2","veiculoId":"vei_3","empresaId":"emp_1",
  "valor":129.90,"diaVencimento":15,"vigenciaInicio":"'"$vigencia_inicio"'"
}')
echo "$c3"
c3_id=$(echo "$c3" | extract_id)

curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d '{
  "contratoId":'"$c3_id"',"competencia":"2026-09",
  "valor":129.90,"vencimento":"'"$futuro_10d"'"
}'
echo -e "\n"

echo "== cli_3 / vei_4 -- contrato novo, sem cobrança ainda =="
curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId":"cli_3","veiculoId":"vei_4","empresaId":"emp_1",
  "valor":149.90,"diaVencimento":5,"vigenciaInicio":"'"$hoje"'"
}'
echo -e "\n"

echo "== status por veículo (o que o arcatrak-server consultaria) =="
for v in vei_1 vei_2 vei_3 vei_4; do
  echo "-- $v --"
  curl -s "$BASE/contratos/status?veiculoId=$v"
  echo
done

echo
echo "== todos os contratos =="
curl -s "$BASE/contratos"
echo
