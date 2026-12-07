#!/usr/bin/env python3
"""
Popula o arcatrak-financeiro com CONTRATOS/COBRANCAS MOCADOS (demo), mas
alinhados de verdade com quem esta bloqueado agora no arcatrak-server.

Diferente do seed-real.sh (que usa cliente/veiculo fixos, hardcoded), este
script:
  1. Pergunta ao arcatrak-server (GET-only, nunca escreve la) quais veiculos
     estao com ativo=false AGORA (bloqueados).
  2. Descobre o(s) cliente(s) donos desses veiculos.
  3. Para CADA UM DESSES CLIENTES, busca TODOS os veiculos dele (nao so o
     bloqueado) -- pra tela de boletos do app mostrar o cliente inteiro,
     com todos os veiculos, nao so o problematico.
  4. Cria no financeiro (dados simulados, nunca reais) um Contrato +
     Cobranca por veiculo, com datas FICTICIAS:
       - veiculo bloqueado  -> cobranca vencida ha alguns dias, sem
         pagamento -> aparece "inadimplente"/atrasado no financeiro,
         batendo com o motivo do bloqueio.
       - demais veiculos do mesmo cliente -> cobranca fake ja paga ->
         aparecem "em dia".
  5. E idempotente: se o veiculo ja tem contrato no financeiro, pula (nao
     duplica a cada execucao).

So mexe no arcatrak-financeiro (contratos/cobrancas/pagamentos simulados).
Nunca escreve no arcatrak-server -- so faz GET la.
"""

import datetime
import json
import random
import sys
from urllib import error, request

BASE_SRV = "https://srv1.arcatrak.com.br/api"
BASE_FIN = "https://financeiro.arcatrak.com.br/api/financeiro"
# Mesma credencial de leitura que o proprio arcatrak-financeiro ja usa pra
# consultar o arcatrak-server (ver application.properties, arcatrak-server.apiKey).
AUTH_SRV = "Basic Zm9udGVsbGVzLmNvc3RhQGdtYWlsLmNvbTp0cmFjY2Fyc2VydmVyMW0="

TODAY = datetime.date.today()


def _http(url, method="GET", body=None, headers=None):
    headers = dict(headers or {})
    data = None
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    req = request.Request(url, data=data, method=method, headers=headers)
    try:
        with request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode("utf-8")
            return json.loads(raw) if raw else {}
    except error.HTTPError as e:
        detail = e.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{method} {url} -> HTTP {e.code}: {detail}") from None


def get_srv(path):
    return _http(f"{BASE_SRV}{path}", headers={"Authorization": AUTH_SRV, "Accept": "application/json"})


def get_fin(path):
    return _http(f"{BASE_FIN}{path}")


def post_fin(path, body):
    return _http(f"{BASE_FIN}{path}", method="POST", body=body)


def main():
    print("== Buscando no arcatrak-server (GET-only) veiculos com ativo=false ==")
    veiculos_todos = get_srv("/veiculos")
    bloqueados = [v for v in veiculos_todos if v.get("ativo") is False and v.get("responsavelId")]

    if not bloqueados:
        print("Nenhum veiculo bloqueado no momento. Nada a fazer.")
        return

    clientes_ids = sorted({v["responsavelId"] for v in bloqueados})
    print(f"{len(bloqueados)} veiculo(s) bloqueado(s), pertencentes a {len(clientes_ids)} cliente(s).")

    resumo = []  # (nome_cliente, clienteId, placa, ativo, status_financeiro)

    for cliente_id in clientes_ids:
        try:
            cliente = get_srv(f"/clientes/uid/{cliente_id}")
        except RuntimeError as e:
            print(f"  aviso: nao consegui buscar cliente {cliente_id}: {e}")
            cliente = None
        nome_cliente = (cliente or {}).get("nome") or cliente_id

        print(f"\n--- Cliente: {nome_cliente} ({cliente_id}) ---")
        veiculos_cliente = get_srv(f"/veiculos/cliente/{cliente_id}")

        for v in veiculos_cliente:
            uid = v.get("uid")
            if not uid:
                continue
            placa = v.get("placa") or v.get("apelido") or "(sem placa)"
            ativo = bool(v.get("ativo", True))
            empresa_id = v.get("empresaId")

            existentes = get_fin(f"/contratos?veiculoId={uid}")
            if existentes:
                print(f"  {placa}: ja tem contrato no financeiro, pulando (nao duplica)")
                resumo.append((nome_cliente, cliente_id, placa, ativo, "ja existia"))
                continue

            contrato = post_fin("/contratos", {
                "clienteId": cliente_id,
                "veiculoId": uid,
                "empresaId": empresa_id,
                "valor": 250.00,
                "diaVencimento": 10,
                "vigenciaInicio": "2026-01-01",
                "vigenciaFim": "2026-12-31",
            })
            contrato_id = contrato["id"]

            if not ativo:
                dias_atraso = random.randint(12, 40)
                vencimento = TODAY - datetime.timedelta(days=dias_atraso)
                post_fin("/cobrancas", {
                    "contratoId": contrato_id,
                    "competencia": vencimento.strftime("%Y-%m"),
                    "valor": 250.00,
                    "vencimento": vencimento.isoformat(),
                })
                print(f"  {placa}: BLOQUEADO -> cobranca ficticia vencida ha {dias_atraso} dias ({vencimento.isoformat()}), nao paga")
                resumo.append((nome_cliente, cliente_id, placa, ativo, f"inadimplente ({dias_atraso}d)"))
            else:
                dias_atras_pagto = random.randint(3, 20)
                vencimento = TODAY - datetime.timedelta(days=dias_atras_pagto)
                cobranca = post_fin("/cobrancas", {
                    "contratoId": contrato_id,
                    "competencia": vencimento.strftime("%Y-%m"),
                    "valor": 250.00,
                    "vencimento": vencimento.isoformat(),
                })
                data_pagamento = vencimento - datetime.timedelta(days=1)
                post_fin("/pagamentos", {
                    "cobrancaId": cobranca["id"],
                    "valorPago": 250.00,
                    "dataPagamento": data_pagamento.isoformat(),
                    "forma": "pix",
                })
                print(f"  {placa}: liberado -> cobranca ficticia paga em {data_pagamento.isoformat()}")
                resumo.append((nome_cliente, cliente_id, placa, ativo, "em dia (paga)"))

    print("\n================ RESUMO: clientes com veiculo bloqueado e TODOS os seus veiculos ================")
    print(f"{'Cliente':30s} | {'Placa':12s} | {'Bloqueio':10s} | Financeiro")
    print("-" * 80)
    for nome, cid, placa, ativo, status in resumo:
        tag = "BLOQUEADO" if not ativo else "liberado"
        print(f"{nome:30s} | {placa:12s} | {tag:10s} | {status}")


if __name__ == "__main__":
    main()
