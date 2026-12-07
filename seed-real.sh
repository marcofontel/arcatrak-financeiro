#!/bin/bash
# Popula o arcatrak-financeiro com CONTRATOS MOCADOS, mas usando
# clienteId/veiculoId REAIS (uid) que existem de verdade no arcatrak-server.
# Cliente/veiculo nunca sao copiados pro banco do financeiro -- eles
# continuam sendo buscados ao vivo pelo endpoint /painel.
#
# Cenario:
#   Cliente "marcos fonteles da costa" (uid -OANofchz7fk-xHE4bUx)
#     -> Veiculo STC5400            : contrato ATIVO, cobranca de agosto ja PAGA
#     -> Veiculo sem placa (OFF47Y) : contrato fica INADIMPLENTE (cobranca vencida, nao paga)
#   Cliente "aldemir de jesus pacheco gomes" (uid -O9zWod38PgDJrCYD94Y)
#     -> Veiculo QRV5A85            : contrato ATIVO, cobranca de setembro ainda nao venceu
#
# Isso prova a regra central: MESMO CLIENTE, dois veiculos, e so um fica
# inadimplente -- o outro continua normal.

set -e
BASE="https://financeiro.arcatrak.com.br/api/financeiro"

json_field() {
  python3 -c "import sys,json;print(json.load(sys.stdin)[\"$1\"])"
}

echo "== Contrato A1 (cliente marcos fonteles, veiculo STC5400) =="
CONTRATO_A1=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId": "-OANofchz7fk-xHE4bUx",
  "veiculoId": "-OAdMDcW4062jdXKWSQn",
  "empresaId": "-O7MAHv9gpNMQhmW0M5T",
  "valor": 250.00,
  "diaVencimento": 10,
  "vigenciaInicio": "2026-01-01",
  "vigenciaFim": "2026-12-31"
}')
echo "$CONTRATO_A1"
ID_A1=$(echo "$CONTRATO_A1" | json_field id)

echo "== Contrato A2 (mesmo cliente, veiculo sem placa) =="
CONTRATO_A2=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId": "-OANofchz7fk-xHE4bUx",
  "veiculoId": "-OFF47YWQwNH5icP8Xa9",
  "empresaId": "-O7MAHv9gpNMQhmW0M5T",
  "valor": 250.00,
  "diaVencimento": 5,
  "vigenciaInicio": "2026-01-01",
  "vigenciaFim": "2026-12-31"
}')
echo "$CONTRATO_A2"
ID_A2=$(echo "$CONTRATO_A2" | json_field id)

echo "== Contrato B1 (cliente aldemir, veiculo QRV5A85) =="
CONTRATO_B1=$(curl -s -X POST "$BASE/contratos" -H "Content-Type: application/json" -d '{
  "clienteId": "-O9zWod38PgDJrCYD94Y",
  "veiculoId": "4e055f6c-9c70-4a52-9a7a-11d9f0c037ef",
  "empresaId": "-O7MAHv9gpNMQhmW0M5T",
  "valor": 199.90,
  "diaVencimento": 10,
  "vigenciaInicio": "2026-01-01",
  "vigenciaFim": "2026-12-31"
}')
echo "$CONTRATO_B1"
ID_B1=$(echo "$CONTRATO_B1" | json_field id)

echo ""
echo "== Cobranca A1: agosto, venceu dia 10, sera marcada como PAGA =="
COBRANCA_A1=$(curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d "{
  \"contratoId\": $ID_A1,
  \"competencia\": \"2026-08\",
  \"valor\": 250.00,
  \"vencimento\": \"2026-08-10\"
}")
echo "$COBRANCA_A1"
COBRANCA_A1_ID=$(echo "$COBRANCA_A1" | json_field id)

echo "== Pagamento da cobranca A1 (deixa o contrato A1 ATIVO/em dia) =="
curl -s -X POST "$BASE/pagamentos" -H "Content-Type: application/json" -d "{
  \"cobrancaId\": $COBRANCA_A1_ID,
  \"valorPago\": 250.00,
  \"dataPagamento\": \"2026-08-09\",
  \"forma\": \"pix\"
}"
echo ""

echo "== Cobranca A2: agosto, venceu dia 5, NAO sera paga (fica inadimplente) =="
curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d "{
  \"contratoId\": $ID_A2,
  \"competencia\": \"2026-08\",
  \"valor\": 250.00,
  \"vencimento\": \"2026-08-05\"
}"
echo ""

echo "== Cobranca B1: setembro, ainda nao venceu =="
curl -s -X POST "$BASE/cobrancas" -H "Content-Type: application/json" -d "{
  \"contratoId\": $ID_B1,
  \"competencia\": \"2026-09\",
  \"valor\": 199.90,
  \"vencimento\": \"2026-09-10\"
}"
echo ""

echo ""
echo "================ STATUS POR VEICULO ================"
echo "-- STC5400 (deve vir ATIVO) --"
curl -s "$BASE/contratos/status?veiculoId=-OAdMDcW4062jdXKWSQn"
echo ""
echo "-- sem placa OFF47Y (deve vir INADIMPLENTE, com dias em atraso) --"
curl -s "$BASE/contratos/status?veiculoId=-OFF47YWQwNH5icP8Xa9"
echo ""
echo "-- QRV5A85 (deve vir ATIVO, cobranca futura) --"
curl -s "$BASE/contratos/status?veiculoId=4e055f6c-9c70-4a52-9a7a-11d9f0c037ef"
echo ""

echo ""
echo "================ PAINEL (com nome/placa reais, ao vivo) ================"
curl -s "$BASE/contratos/painel" | python3 -m json.tool
