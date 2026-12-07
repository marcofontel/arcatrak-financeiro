# arcatrak-financeiro

Serviço financeiro (contratos, cobranças, boletos) do Arcatrak — separado do
`arcatrak-server`, integrado só por API. Ver o documento de estratégia completo
(artifact publicado na conversa) para o raciocínio por trás de cada decisão.

## Regra que não muda em nenhuma fase

Este serviço nunca lê, escreve ou referencia `Equipamento`/`Command` do
arcatrak-server, e nunca escreve no cadastro de usuário. Ele só lê cadastro
(cliente/veículo) e responde quando é consultado sobre status de contrato.

## Rodando localmente

```
./gradlew run
```

Sobe em `http://localhost:8081`, com um banco H2 local em `./data/`.

## Estado da Fase 1

- Contrato → Cobrança → Boleto (via `ManualPaymentProvider`, sem chamada
  bancária) → Pagamento: funciona de ponta a ponta.
- `StatusResource` (`GET /financeiro/contratos/status?veiculoId=`) já existe —
  é a rota que o arcatrak-server vai consultar quando quiser.
- `GET /financeiro/boletos` (com `clienteId`, `veiculoId` e/ou `status`
  opcionais) já existe — serve tanto a gestão interna (por veículo ou
  carteira toda) quanto o app do cliente (por `clienteId`, agrupável por
  veículo no próprio app). A autenticação continua sendo sempre feita pelo
  arcatrak-server: é ele quem chama esta rota já autenticado, repassando o
  `clienteId` do usuário logado — o app nunca fala direto com este serviço.
- `ArcatrakServerClient` está com a URL do arcatrak-server como configuração
  (`application.properties`), mas ainda não foi testado contra uma instância
  real.
- **Não compilado nesta sessão** — foi escrito num ambiente sem JDK 17 e sem
  acesso à internet para baixar as dependências. Primeiro passo: abrir no
  IntelliJ (que já tem o JDK 17 do arcatrak-server) e rodar `./gradlew build`.

## Não existe ainda (de propósito)

`ContaBancária` (entra na Fase 2, com o primeiro PSP real), autenticação de
serviço entre os dois backends, qualquer tela de painel, job de watchdog
periódico (o cálculo de atraso hoje é sob demanda, dentro do `StatusResource`).
