export type StatusTransacao =
  | "PRE_AUTORIZADA"
  | "APROVADA"
  | "NEGADA"
  | "CAPTURADA"
  | "ESTORNADA"
  | "CHARGEBACK";

export interface TransacaoResumo {
  transacaoId: string;
  valor: number;
  moeda: string;
  status: StatusTransacao;
  canal: string;
  estabelecimento: string;
  cidade: string;
  cartaoMascarado: string;
  dataHora: string;
}

export interface Alerta {
  alertaId: string;
  usuarioId: string;
  transacoesId: string[];
  quantidadeTransacoes: number;
  valorTotalAcumulado: number;
  motivos: string[];
  janelaInicio: string;
  janelaFim: string;
  dataHoraGeracao: string;
}

export interface UsuarioExtrato {
  usuarioId: string;
  cartoesMascara: string[];
  statusBloqueio: string;
  volumeTotal: number;
  quantidadeTransacoes: number;
  ultimaTransacaoEm: string | null;
  transacoes: TransacaoResumo[];
  alertas: Array<{
    alertaId: string;
    quantidadeTransacoes: number;
    valorTotalAcumulado: number;
    motivos: string[];
    dataHoraGeracao: string;
  }>;
  ultimaAtualizacao: string;
}

export interface Pagina<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface TransacaoCriada {
  transacaoId: string;
  status: StatusTransacao;
  criadaEm: string;
}

export interface NovaTransacao {
  id: string;
  codigoAutorizacao: string | null;
  usuarioId: string;
  cartao: {
    token: string;
    ultimosQuatroDigitos: string;
    bandeira: string;
    tipo: "CREDITO" | "DEBITO";
  };
  valor: number;
  moeda: string;
  parcelas: number;
  status: StatusTransacao;
  estabelecimento: {
    nome: string;
    categoriaMcc: string;
    cidade: string;
    estado: string;
    pais: string;
  };
  canal: string;
  dispositivoIp: string;
  dataHora: string;
}
