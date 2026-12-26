import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  alterarStatus,
  consultarAlerta,
  consultarAlertas,
  consultarUsuario,
  registrarTransacao,
} from "./api";
import type {
  Alerta,
  NovaTransacao,
  StatusTransacao,
  TransacaoCriada,
  TransacaoResumo,
  UsuarioExtrato,
} from "./types";

const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const dateTime = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });

function formText(form: FormData, name: string): string {
  const value = form.get(name);
  if (typeof value !== "string" || value.trim() === "") {
    throw new Error(`O campo ${name} é obrigatório.`);
  }
  return value.trim();
}

function formChoice<T extends string>(form: FormData, name: string, choices: readonly T[]): T {
  const value = formText(form, name);
  const choice = choices.find((option) => option === value);
  if (!choice) {
    throw new Error(`O campo ${name} contém uma opção inválida.`);
  }
  return choice;
}

function payloadFromForm(form: FormData, id: string, dataHora: string): NovaTransacao {
  return {
    id: `tx-${id}`,
    codigoAutorizacao: form.get("codigoAutorizacao")?.toString() || null,
    usuarioId: formText(form, "usuarioId"),
    cartao: {
      token: formText(form, "cartaoToken"),
      ultimosQuatroDigitos: formText(form, "ultimosQuatroDigitos"),
      bandeira: formText(form, "bandeira"),
      tipo: formChoice(form, "tipoCartao", ["CREDITO", "DEBITO"]),
    },
    valor: Number(formText(form, "valor")),
    moeda: "BRL",
    parcelas: Number(formText(form, "parcelas")),
    status: formChoice(form, "status", [
      "PRE_AUTORIZADA", "APROVADA", "NEGADA", "CAPTURADA", "ESTORNADA", "CHARGEBACK",
    ]),
    estabelecimento: {
      nome: formText(form, "estabelecimento"),
      categoriaMcc: formText(form, "mcc"),
      cidade: formText(form, "cidade"),
      estado: formText(form, "estado"),
      pais: "BR",
    },
    canal: formText(form, "canal"),
    dispositivoIp: "painel-web",
    dataHora,
  };
}

function availableTransitions(status: StatusTransacao): StatusTransacao[] {
  switch (status) {
    case "PRE_AUTORIZADA":
      return ["APROVADA", "NEGADA", "ESTORNADA"];
    case "APROVADA":
      return ["CAPTURADA", "ESTORNADA", "CHARGEBACK"];
    case "CAPTURADA":
      return ["ESTORNADA", "CHARGEBACK"];
    case "NEGADA":
    case "ESTORNADA":
    case "CHARGEBACK":
      return [];
  }
}

function labelStatus(status: string): string {
  return status.replaceAll("_", " ");
}

export default function App() {
  const [usuarioId, setUsuarioId] = useState("cliente-demo-01");
  const [extrato, setExtrato] = useState<UsuarioExtrato | null>(null);
  const [alertas, setAlertas] = useState<Alerta[]>([]);
  const [paginaAlertas, setPaginaAlertas] = useState(0);
  const [alertaSelecionado, setAlertaSelecionado] = useState<Alerta | null>(null);
  const [mensagem, setMensagem] = useState("");
  const [erro, setErro] = useState("");
  const [carregando, setCarregando] = useState(false);
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [transacaoId, setTransacaoId] = useState(() => crypto.randomUUID());
  const [transacaoDataHora, setTransacaoDataHora] = useState(() => new Date().toISOString());

  const executar = useCallback(async (action: () => Promise<void>) => {
    setCarregando(true);
    setErro("");
    setMensagem("");
    try {
      await action();
    } catch (reason) {
      setErro(reason instanceof Error ? reason.message : "Não foi possível concluir a operação.");
    } finally {
      setCarregando(false);
    }
  }, []);

  const carregarUsuario = useCallback(async (id = usuarioId) => {
    const result = await consultarUsuario(id);
    setExtrato(result);
  }, [usuarioId]);

  const carregarAlertas = useCallback(async (page = paginaAlertas) => {
    const result = await consultarAlertas(page);
    setAlertas(result.items);
  }, [paginaAlertas]);

  useEffect(() => {
    void executar(async () => {
      await Promise.all([carregarUsuario(), carregarAlertas()]);
    });
  }, []);

  async function enviarTransacao(event: FormEvent<HTMLFormElement>) {
  console.log('Enviar transações ------------------------------');
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    await executar(async () => {
      const response: TransacaoCriada = await registrarTransacao(
        payloadFromForm(form, transacaoId, transacaoDataHora),
        idempotencyKey,
      );
      console.log('response ---' + form);
      console.log('A visão será atualizada pelo fluxo de eventos. ------------------------------');
      setMensagem(`Transação ${response.transacaoId} recebida. A visão será atualizada pelo fluxo de eventos.`);
      setExtrato(null);
      setIdempotencyKey(crypto.randomUUID());
      setTransacaoId(crypto.randomUUID());
      setTransacaoDataHora(new Date().toISOString());
    });
  }

  async function atualizarStatus(transacao: TransacaoResumo, status: StatusTransacao) {
    await executar(async () => {
      const response = await alterarStatus(transacao.transacaoId, status);
      setMensagem(`Transação atualizada para ${labelStatus(response.status)}.`);
      setExtrato((current) => current && ({
        ...current,
        transacoes: current.transacoes.map((item) => item.transacaoId === transacao.transacaoId
          ? { ...item, status }
          : item),
      }));
    });
  }

  async function abrirAlerta(alertaId: string) {
    await executar(async () => {
      setAlertaSelecionado(await consultarAlerta(alertaId));
    });
  }

  async function mudarPaginaAlertas(direcao: number) {
    const next = Math.max(0, paginaAlertas + direcao);
    await executar(async () => {
      await carregarAlertas(next);
      setPaginaAlertas(next);
    });
  }

  return (
    <main className="shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="Sentinela início">
          <span className="brand-mark">S</span>
          <span>SENTINELA <small>ANTIFRAUDE</small></span>
        </a>
        <div className="topbar-right">
          <span className="live-dot" /> Monitoramento ativo
          <a className="docs-link" href="/swagger-ui.html" target="_blank" rel="noreferrer">API Docs ↗</a>
        </div>
      </header>

      <section className="hero">
        <div>
          <p className="eyebrow">CENTRO DE OPERAÇÕES · TEMPO REAL</p>
          <h1>Visão antifraude</h1>
          <p className="hero-copy">Acompanhe transações, sinais de risco e ações preventivas em um só lugar.</p>
        </div>
        <div className="system-state"><span className="live-dot" /> Todos os sistemas operacionais</div>
      </section>

      {erro && <div className="notice error" role="alert">{erro}</div>}
      {mensagem && <div className="notice success" role="status">{mensagem}</div>}

      <section className="metrics" aria-label="Resumo do usuário consultado">
        <Metric label="STATUS DA CONTA" value={extrato?.statusBloqueio ?? "—"} accent={extrato?.statusBloqueio === "ATIVO"} />
        <Metric label="VOLUME MONITORADO" value={extrato ? money.format(extrato.volumeTotal) : "—"} />
        <Metric label="TRANSAÇÕES" value={extrato?.quantidadeTransacoes.toString() ?? "—"} />
        <Metric label="ALERTAS DE RISCO" value={extrato?.alertas.length.toString() ?? "—"} danger={Boolean(extrato?.alertas.length)} />
      </section>

      <div className="content-grid">
        <section className="panel transaction-panel">
          <PanelHeading kicker="ENTRADA DE EVENTOS" title="Registrar transação" />
          <form
            className="transaction-form"
            onSubmit={enviarTransacao}
            onChange={() => {
              setIdempotencyKey(crypto.randomUUID());
              setTransacaoId(crypto.randomUUID());
              setTransacaoDataHora(new Date().toISOString());
            }}
          >
            <label className="field full">
              <span>Identificador do usuário</span>
              <input name="usuarioId" value={usuarioId} onChange={(event) => setUsuarioId(event.target.value)} required />
            </label>
            <label className="field">
              <span>Token do cartão <small>não informe PAN</small></span>
              <input name="cartaoToken" defaultValue="tok-demo-8c31" required />
            </label>
            <label className="field">
              <span>Últimos 4 dígitos</span>
              <input name="ultimosQuatroDigitos" inputMode="numeric" pattern="[0-9]{4}" maxLength={4} defaultValue="1842" required />
            </label>
            <label className="field">
              <span>Bandeira</span>
              <select name="bandeira" defaultValue="VISA"><option>VISA</option><option>MASTERCARD</option><option>ELO</option></select>
            </label>
            <label className="field">
              <span>Tipo</span>
              <select name="tipoCartao" defaultValue="CREDITO"><option value="CREDITO">Crédito</option><option value="DEBITO">Débito</option></select>
            </label>
            <label className="field">
              <span>Valor (BRL)</span>
              <input name="valor" type="number" min="0.01" step="0.01" defaultValue="125.50" required />
            </label>
            <label className="field">
              <span>Parcelas</span>
              <input name="parcelas" type="number" min="1" max="24" defaultValue="1" required />
            </label>
            <label className="field">
              <span>Canal</span>
              <select name="canal" defaultValue="ECOMMERCE">
                <option value="ECOMMERCE">E-commerce</option>
                <option value="POS_CHIP">POS chip</option>
                <option value="CONTACTLESS_NFC">Contactless NFC</option>
                <option value="RECORRENTE">Recorrente</option>
                <option value="CROSS_BORDER">Cross-border</option>
              </select>
            </label>
            <label className="field">
              <span>Status inicial</span>
              <select name="status" defaultValue="APROVADA">
                <option value="APROVADA">Aprovada</option>
                <option value="NEGADA">Negada</option>
                <option value="PRE_AUTORIZADA">Pré-autorizada</option>
              </select>
            </label>
            <label className="field">
              <span>Estabelecimento</span>
              <input name="estabelecimento" defaultValue="Mercado Central" required />
            </label>
            <label className="field">
              <span>MCC</span>
              <input name="mcc" inputMode="numeric" pattern="[0-9]{4}" maxLength={4} defaultValue="5411" required />
            </label>
            <label className="field">
              <span>Cidade</span>
              <input name="cidade" defaultValue="São Paulo" required />
            </label>
            <label className="field">
              <span>Estado</span>
              <input name="estado" maxLength={2} defaultValue="SP" required />
            </label>
            <label className="field">
              <span>Código de autorização <small>opcional</small></span>
              <input name="codigoAutorizacao" placeholder="Gerado pela adquirente" />
            </label>
            <button className="primary-button full" disabled={carregando}>
              {carregando ? "Processando…" : "Enviar transação"}
              <span aria-hidden="true">→</span>
            </button>
            <p className="form-note full">Uma chave de idempotência é gerada para evitar duplicidade em retentativas.</p>
          </form>
        </section>

        <section className="panel user-panel">
          <PanelHeading kicker="VISÃO CONSOLIDADA" title="Atividade do usuário" />
          <form className="search-row" onSubmit={(event) => {
            event.preventDefault();
            void executar(() => carregarUsuario());
          }}>
            <input aria-label="ID do usuário" value={usuarioId} onChange={(event) => setUsuarioId(event.target.value)} />
            <button className="secondary-button" disabled={carregando}>Consultar</button>
          </form>
          {extrato ? (
            <>
              <div className="user-summary">
                <div className="avatar">{extrato.usuarioId.slice(0, 1).toUpperCase()}</div>
                <div><strong>{extrato.usuarioId}</strong><span>Cartões: {extrato.cartoesMascara.join(", ") || "nenhum"}</span></div>
                <span className={`status-pill ${extrato.statusBloqueio === "ATIVO" ? "active" : "blocked"}`}>{extrato.statusBloqueio}</span>
              </div>
              <div className="section-title"><strong>Transações recentes</strong><span>{extrato.transacoes.length} últimas</span></div>
              <div className="transaction-list">
                {extrato.transacoes.length === 0 && <p className="empty-state">Nenhuma transação projetada para este usuário.</p>}
                {extrato.transacoes.slice().reverse().map((transaction) => (
                  <TransactionRow key={transaction.transacaoId} transaction={transaction} onStatus={atualizarStatus} />
                ))}
              </div>
            </>
          ) : (
            <div className="empty-state large">Consulte um usuário para ver o extrato consolidado.</div>
          )}
        </section>
      </div>

      <section className="panel alerts-panel">
        <div className="alerts-heading">
          <PanelHeading kicker="DETECÇÃO EM JANELA DESLIZANTE · 1 MINUTO" title="Alertas de fraude" />
          <div className="pager">
            <button className="icon-button" onClick={() => void mudarPaginaAlertas(-1)} disabled={paginaAlertas === 0 || carregando} aria-label="Página anterior">←</button>
            <span>Página {paginaAlertas + 1}</span>
            <button className="icon-button" onClick={() => void mudarPaginaAlertas(1)} disabled={alertas.length < 10 || carregando} aria-label="Próxima página">→</button>
          </div>
        </div>
        <div className="alert-table-wrap">
          <table>
            <thead><tr><th>ALERTA</th><th>USUÁRIO</th><th>TRANSAÇÕES</th><th>VALOR ACUMULADO</th><th>MOTIVOS</th><th>GERADO EM</th><th /></tr></thead>
            <tbody>
              {alertas.map((alerta) => (
                <tr key={alerta.alertaId}>
                  <td><span className="alert-id">{alerta.alertaId.slice(0, 8)}</span></td>
                  <td>{alerta.usuarioId}</td>
                  <td>{alerta.quantidadeTransacoes}</td>
                  <td>{money.format(alerta.valorTotalAcumulado)}</td>
                  <td><div className="reason-list">{alerta.motivos.map((reason) => <span className="reason-tag" key={reason}>{reason.replaceAll("_", " ")}</span>)}</div></td>
                  <td>{dateTime.format(new Date(alerta.dataHoraGeracao))}</td>
                  <td><button className="text-button" onClick={() => void abrirAlerta(alerta.alertaId)}>Detalhes</button></td>
                </tr>
              ))}
              {alertas.length === 0 && <tr><td className="empty-cell" colSpan={7}>Nenhum alerta registrado nesta página.</td></tr>}
            </tbody>
          </table>
        </div>
      </section>

      {alertaSelecionado && (
        <div className="modal-backdrop" role="presentation" onClick={() => setAlertaSelecionado(null)}>
          <section className="modal panel" role="dialog" aria-modal="true" aria-labelledby="alert-title" onClick={(event) => event.stopPropagation()}>
            <button className="modal-close" onClick={() => setAlertaSelecionado(null)} aria-label="Fechar">×</button>
            <PanelHeading kicker="DETALHES DO EVENTO" title="Alerta de fraude" />
            <h2 id="alert-title" className="detail-id">{alertaSelecionado.alertaId}</h2>
            <dl className="detail-grid">
              <div><dt>Usuário</dt><dd>{alertaSelecionado.usuarioId}</dd></div>
              <div><dt>Transações</dt><dd>{alertaSelecionado.quantidadeTransacoes}</dd></div>
              <div><dt>Valor acumulado</dt><dd>{money.format(alertaSelecionado.valorTotalAcumulado)}</dd></div>
              <div><dt>Janela</dt><dd>{dateTime.format(new Date(alertaSelecionado.janelaInicio))} – {dateTime.format(new Date(alertaSelecionado.janelaFim))}</dd></div>
            </dl>
            <p className="modal-label">Sinais identificados</p>
            <div className="reason-list">{alertaSelecionado.motivos.map((reason) => <span className="reason-tag" key={reason}>{reason.replaceAll("_", " ")}</span>)}</div>
            <p className="modal-label">Transações incluídas</p>
            <div className="id-list">{alertaSelecionado.transacoesId.map((id) => <code key={id}>{id}</code>)}</div>
          </section>
        </div>
      )}
      <footer className="footer">Sentinela · Monitoramento de risco em tempo real <span>Dados de cartão são tokenizados e mascarados.</span></footer>
    </main>
  );
}

function Metric({ label, value, accent = false, danger = false }: { label: string; value: string; accent?: boolean; danger?: boolean }) {
  return <article className="metric-card"><span>{label}</span><strong className={accent ? "green" : danger ? "red" : ""}>{value}</strong></article>;
}

function PanelHeading({ kicker, title }: { kicker: string; title: string }) {
  return <div className="panel-heading"><p className="eyebrow">{kicker}</p><h2>{title}</h2></div>;
}

function TransactionRow({ transaction, onStatus }: {
  transaction: TransacaoResumo;
  onStatus: (transaction: TransacaoResumo, status: StatusTransacao) => Promise<void>;
}) {
  const transitions = availableTransitions(transaction.status);
  return (
    <article className="transaction-row">
      <div className="transaction-icon">↗</div>
      <div className="transaction-description">
        <strong>{transaction.estabelecimento}</strong>
        <span>{transaction.cidade} · {transaction.cartaoMascarado} · {dateTime.format(new Date(transaction.dataHora))}</span>
      </div>
      <div className="transaction-amount"><strong>{money.format(transaction.valor)}</strong><span>{labelStatus(transaction.status)}</span></div>
      {transitions.length > 0 && (
        <select
          aria-label={`Alterar status da transação ${transaction.transacaoId}`}
          value=""
          onChange={(event) => {
            const nextStatus = transitions.find((status) => status === event.target.value);
            if (nextStatus) void onStatus(transaction, nextStatus);
          }}
        >
          <option value="">Ação</option>
          {transitions.map((status) => <option value={status} key={status}>{labelStatus(status)}</option>)}
        </select>
      )}
    </article>
  );
}
