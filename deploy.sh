#!/usr/bin/env bash
# Builda, empacota e sobe o arcatrak-financeiro pro servidor de producao
# num comando so. Uso: ./deploy.sh
#
# Se as bibliotecas (lib/*.jar, fora o do proprio app) e os scripts de bin/
# forem iguais aos do servidor, envia so o arcatrak-financeiro.jar (~0,2 MB);
# senao, envia o pacote completo (~24 MB).

set -euo pipefail

SSH_HOST="root@srv1.arcatrak.com.br"
SERVICE="arcatrak-financeiro"
APP_JAR="arcatrak-financeiro.jar"

cd "$(dirname "$0")"

echo "==> Compilando..."
./gradlew installDist

INSTALL_DIR="build/install/$SERVICE"

# Assinatura das libs + bin (sem o jar do app): "hash  caminho" por linha,
# na mesma ordem e formato aqui (shasum) e no servidor (sha256sum).
echo "==> Comparando bibliotecas com o servidor..."
LOCAL_SUM="$(cd "$INSTALL_DIR" && ls lib/*.jar bin/* | grep -v "^lib/$APP_JAR\$" | LC_ALL=C sort | xargs shasum -a 256)"
REMOTE_SUM="$(ssh "$SSH_HOST" "cd /opt/$SERVICE 2>/dev/null && ls lib/*.jar bin/* | grep -v '^lib/$APP_JAR\$' | LC_ALL=C sort | xargs sha256sum" 2>/dev/null || true)"

if [ -n "$REMOTE_SUM" ] && [ "$LOCAL_SUM" = "$REMOTE_SUM" ]; then
  MODO="jar"
  echo "==> Bibliotecas iguais: enviando so o $APP_JAR..."
  scp -q "$INSTALL_DIR/lib/$APP_JAR" "$SSH_HOST:/tmp/$APP_JAR"
else
  MODO="completo"
  echo "==> Bibliotecas mudaram (ou primeira vez): empacotando tudo..."
  TARBALL="$(mktemp /tmp/arcatrak-financeiro-XXXXXX).tar.gz"
  tar -czf "$TARBALL" -C build/install "$SERVICE"
  echo "==> Enviando pro servidor..."
  scp -q "$TARBALL" "$SSH_HOST:/tmp/arcatrak-financeiro.tar.gz"
  rm -f "$TARBALL"
fi

echo "==> Atualizando e reiniciando no servidor..."
ssh "$SSH_HOST" "MODO=$MODO bash -s" <<'REMOTE'
set -euo pipefail
SERVICE="arcatrak-financeiro"
APP_JAR="arcatrak-financeiro.jar"
# descobre o usuario real do servico a partir do proprio unit file;
# se nao houver User= dedicado, o servico roda como root e nao
# precisa (nem deve) de chown nenhum
SERVICE_USER="$(systemctl show -p User --value "$SERVICE" 2>/dev/null || true)"

systemctl stop "$SERVICE"
if [ "$MODO" = "jar" ]; then
  cp "/tmp/$APP_JAR" "/opt/$SERVICE/lib/$APP_JAR"
else
  tar -xzf /tmp/arcatrak-financeiro.tar.gz -C /opt
fi
if [ -n "$SERVICE_USER" ] && [ "$SERVICE_USER" != "root" ]; then
  echo "Usuario de servico dedicado detectado: $SERVICE_USER"
  chown -R "$SERVICE_USER:$SERVICE_USER" "/opt/$SERVICE"
else
  echo "Servico roda como root (sem User= dedicado) -- pulando chown."
fi
systemctl start "$SERVICE"
sleep 1
if ! systemctl is-active --quiet "$SERVICE"; then
  echo "FALHOU AO SUBIR -- ultimas linhas do log:"
  journalctl -u "$SERVICE" -n 30 --no-pager
  exit 1
fi
echo "Servico no ar."
REMOTE

echo "==> Testando..."
curl -s "https://financeiro.arcatrak.com.br/api/financeiro/contratos/painel" | python3 -m json.tool | head -20
echo "==> Deploy concluido."
