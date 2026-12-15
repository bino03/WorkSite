package com.management.managementapi.dto.error;
// TRATAMENTOS DE ERROS ✅✅

/**
 * Enum centralizado para todos os códigos de erro da aplicação.
 * Organizado por módulos e tipos de operação.
 */
public enum ErrorCode {

    // ========================================================================
    // ERROS GENÉRICOS (ERR_xxx)
    // ========================================================================
    INTERNAL_SERVER_ERROR("ERR_001", "Erro interno do servidor"),
    VALIDATION_ERROR("ERR_002", "Erro de validação"),
    RESOURCE_NOT_FOUND("ERR_003", "Recurso não encontrado"),
    UNAUTHORIZED("ERR_004", "Não autorizado"),
    FORBIDDEN("ERR_005", "Acesso negado"),
    BAD_REQUEST("ERR_006", "Pedido inválido"),
    CONFLICT("ERR_007", "Conflito de dados"),
    METHOD_NOT_ALLOWED("ERR_008", "Método não permitido"),
    UNSUPPORTED_MEDIA_TYPE("ERR_009", "Tipo de media não suportado"),
    REQUEST_TIMEOUT("ERR_010", "Tempo de pedido esgotado"),
    RATE_LIMIT_EXCEEDED("ERR_011", "Limite de pedidos excedido"),
    SERVICE_UNAVAILABLE("ERR_012", "Serviço temporariamente indisponível"),

    // CRUD básico

    // Validação de dados básicos

    // Relações/Associações - Agency

    // Relações/Associações - Type/Subtype

    // Relações/Associações - Enterprise/Building
    ASSET_ENTERPRISE_NOT_FOUND("ASSET_030", "Empresa não encontrada"),

    // Relações/Associações - Development

    // Relações/Associações - Location

    // Relações/Associações - Contact

    // Description

    // Tags

    // Divisions (tipologias/divisões)

    // Settings

    // Estado/Status

    // Operações específicas

    // Upload geral
    MEDIA_UPLOAD_ERROR("MEDIA_010", "Erro ao fazer upload de media"),
    MEDIA_UPLOAD_FAILED("MEDIA_011", "Falha no upload de media"),
    MEDIA_INVALID_TYPE("MEDIA_012", "Tipo de media inválido"),
    MEDIA_SIZE_EXCEEDED("MEDIA_013", "Tamanho do ficheiro de media excedido"),
    MEDIA_EMPTY("MEDIA_014", "Ficheiro de media vazio"),
    MEDIA_CORRUPTED("MEDIA_015", "Ficheiro de media corrompido"),

    // Banner específico
    MEDIA_BANNER_UPLOAD_ERROR("MEDIA_020", "Erro ao fazer upload do banner"),
    MEDIA_BANNER_INVALID_TYPE("MEDIA_021", "Tipo de ficheiro de banner inválido"),
    MEDIA_BANNER_SIZE_EXCEEDED("MEDIA_022", "Tamanho do banner excedido"),
    MEDIA_BANNER_NOT_FOUND("MEDIA_023", "Banner não encontrado"),
    MEDIA_BANNER_DELETE_ERROR("MEDIA_024", "Erro ao eliminar banner"),

    // Gallery
    MEDIA_GALLERY_UPLOAD_ERROR("MEDIA_030", "Erro ao fazer upload da galeria"),
    MEDIA_GALLERY_INVALID_TYPE("MEDIA_031", "Tipo de ficheiro de galeria inválido"),
    MEDIA_GALLERY_SIZE_EXCEEDED("MEDIA_032", "Tamanho de ficheiro da galeria excedido"),
    MEDIA_GALLERY_LIMIT_EXCEEDED("MEDIA_033", "Limite de fotos na galeria excedido"),
    MEDIA_GALLERY_NOT_FOUND("MEDIA_034", "Item da galeria não encontrado"),
    MEDIA_GALLERY_DELETE_ERROR("MEDIA_035", "Erro ao eliminar item da galeria"),
    MEDIA_GALLERY_METADATA_MISMATCH("MEDIA_036", "Metadados da galeria não correspondem aos ficheiros"),

    // Operações em media
    MEDIA_NOT_FOUND("MEDIA_040", "Media não encontrado"),
    MEDIA_DELETE_ERROR("MEDIA_041", "Erro ao eliminar media"),
    MEDIA_UPDATE_ERROR("MEDIA_042", "Erro ao atualizar media"),
    MEDIA_DOWNLOAD_ERROR("MEDIA_043", "Erro ao descarregar media"),
    MEDIA_REORDER_ERROR("MEDIA_044", "Erro ao reordenar media"),
    MEDIA_ASSET_NOT_FOUND("MEDIA_045", "Asset da media não encontrado"),
    MEDIA_INVALID_ENTITY_TYPE("MEDIA_046", "Tipo de entidade inválido"),
    MEDIA_FETCH_ERROR("MEDIA_047", "Erro ao buscar media"),
    MEDIA_DUPLICATE_IDS("MEDIA_048", "Existem IDs de foto duplicados"),
    MEDIA_NOT_IN_ASSET("MEDIA_049", "Foto não pertence ao asset"),
    MEDIA_DUPLICATE_SORT_ORDERS("MEDIA_050", "Existem sort_orders duplicados"),
    MEDIA_INVALID_SORT_ORDER("MEDIA_051", "Sort order não pode ser negativo"),

    // ========================================================================
    // DOCUMENTOS (DOC_xxx)
    // ========================================================================
    DOCUMENT_NOT_FOUND("DOC_001", "Documento não encontrado"),
    DOCUMENT_CREATE_ERROR("DOC_002", "Erro ao criar documento"),
    DOCUMENT_UPDATE_ERROR("DOC_003", "Erro ao atualizar documento"),
    DOCUMENT_DELETE_ERROR("DOC_004", "Erro ao eliminar documento"),
    DOCUMENT_UPLOAD_ERROR("DOC_005", "Erro ao fazer upload do documento"),
    DOCUMENT_DOWNLOAD_ERROR("DOC_006", "Erro ao descarregar documento"),
    DOCUMENT_INVALID_TYPE("DOC_007", "Tipo de documento inválido"),
    DOCUMENT_SIZE_EXCEEDED("DOC_008", "Tamanho do documento excedido"),
    DOCUMENT_ASSET_NOT_FOUND("DOC_009", "Asset do documento não encontrado"),
    DOCUMENT_EMPTY("DOC_010", "Documento vazio"),
    DOCUMENT_CORRUPTED("DOC_011", "Documento corrompido"),
    DOCUMENT_PROCESSING_ERROR("DOC_012", "Erro ao processar documento"),

    // ========================================================================
    // LICENÇAS/CERTIFICADOS ENERGÉTICOS (LICENSE_xxx)
    // ========================================================================
    LICENSE_NOT_FOUND("LICENSE_001", "Licença não encontrada"),
    LICENSE_CREATE_ERROR("LICENSE_002", "Erro ao criar licença"),
    LICENSE_UPDATE_ERROR("LICENSE_003", "Erro ao atualizar licença"),
    LICENSE_DELETE_ERROR("LICENSE_004", "Erro ao eliminar licença"),
    LICENSE_UPLOAD_ERROR("LICENSE_005", "Erro ao fazer upload da licença"),
    LICENSE_ASSET_NOT_FOUND("LICENSE_006", "Asset da licença não encontrado"),
    LICENSE_INVALID_CLASS("LICENSE_007", "Classe energética inválida"),
    LICENSE_INVALID_DATE("LICENSE_008", "Data da licença inválida"),
    LICENSE_EXPIRED("LICENSE_009", "Licença expirada"),
    LICENSE_DUPLICATE_NUMBER("LICENSE_010", "Número de licença duplicado"),
    LICENSE_INVALID_NUMBER("LICENSE_011", "Número de licença inválido"),
    LICENSE_FILE_REQUIRED("LICENSE_012", "Ficheiro de licença é obrigatório"),
    LICENSE_PROCESSING_ERROR("LICENSE_013", "Erro ao processar licença"),

    // ========================================================================
    // FICHEIROS/UPLOAD (FILE_xxx)
    // ========================================================================
    FILE_UPLOAD_ERROR("FILE_001", "Erro no upload do ficheiro"),
    FILE_SIZE_EXCEEDED("FILE_002", "Tamanho do ficheiro excedido"),
    FILE_TYPE_NOT_ALLOWED("FILE_003", "Tipo de ficheiro não permitido"),
    FILE_NOT_FOUND("FILE_004", "Ficheiro não encontrado"),
    FILE_DELETE_ERROR("FILE_005", "Erro ao eliminar ficheiro"),
    FILE_DOWNLOAD_ERROR("FILE_006", "Erro ao descarregar ficheiro"),
    FILE_CORRUPTED("FILE_007", "Ficheiro corrompido"),
    FILE_EMPTY("FILE_008", "Ficheiro vazio"),
    FILE_NAME_INVALID("FILE_009", "Nome do ficheiro inválido"),
    FILE_STORAGE_ERROR("FILE_010", "Erro no armazenamento do ficheiro"),
    FILE_COMPRESSION_ERROR("FILE_011", "Erro ao comprimir ficheiro"),
    FILE_EXTRACTION_ERROR("FILE_012", "Erro ao extrair ficheiro"),
    FILE_MIME_TYPE_INVALID("FILE_013", "Tipo MIME do ficheiro inválido"),
    FILE_EXTENSION_INVALID("FILE_014", "Extensão do ficheiro inválida"),
    FILE_READ_ERROR("FILE_015", "Erro ao ler ficheiro"),

    // ========================================================================
    // UPLOAD REQUESTS (UPLOAD_xxx)
    // ========================================================================

    UPLOAD_REQUEST_NOT_FOUND("UPLOAD_001", "Pedido de upload não encontrado"),
    UPLOAD_REQUEST_INVALID_STATUS("UPLOAD_002", "Estado do pedido de upload inválido"),
    UPLOAD_REQUEST_ENERGY_DATA_MISSING("UPLOAD_003", "Dados energéticos do imóvel em falta"),

    // Imagens
    IMAGE_INVALID_FORMAT("FILE_020", "Formato de imagem inválido"),
    IMAGE_SIZE_EXCEEDED("FILE_021", "Tamanho da imagem excedido"),
    IMAGE_DIMENSIONS_INVALID("FILE_022", "Dimensões da imagem inválidas"),
    IMAGE_PROCESSING_ERROR("FILE_023", "Erro ao processar imagem"),

    // Vídeos
    VIDEO_INVALID_FORMAT("FILE_030", "Formato de vídeo inválido"),
    VIDEO_SIZE_EXCEEDED("FILE_031", "Tamanho do vídeo excedido"),
    VIDEO_DURATION_EXCEEDED("FILE_032", "Duração do vídeo excedida"),
    VIDEO_PROCESSING_ERROR("FILE_033", "Erro ao processar vídeo"),

    // PDFs

    // ========================================================================
    // STORAGE (SUPABASE) (STORAGE_xxx)
    // ========================================================================
    STORAGE_CONNECTION_ERROR("STORAGE_001", "Erro de conexão com o storage"),
    STORAGE_UPLOAD_ERROR("STORAGE_002", "Erro ao fazer upload para o storage"),
    STORAGE_DELETE_ERROR("STORAGE_003", "Erro ao eliminar do storage"),
    STORAGE_DOWNLOAD_ERROR("STORAGE_004", "Erro ao descarregar do storage"),
    STORAGE_BUCKET_NOT_FOUND("STORAGE_005", "Bucket do storage não encontrado"),
    STORAGE_FILE_NOT_FOUND("STORAGE_006", "Ficheiro não encontrado no storage"),
    STORAGE_QUOTA_EXCEEDED("STORAGE_007", "Quota de storage excedida"),
    STORAGE_PERMISSION_DENIED("STORAGE_008", "Permissão negada no storage"),
    STORAGE_SIGNED_URL_ERROR("STORAGE_009", "Erro ao gerar URL assinado"),
    STORAGE_INVALID_PATH("STORAGE_010", "Caminho de storage inválido"),
    STORAGE_UPLOAD_TIMEOUT("STORAGE_011", "Timeout no upload para storage"),
    STORAGE_DOWNLOAD_TIMEOUT("STORAGE_012", "Timeout no download do storage"),
    STORAGE_BUCKET_CREATE_ERROR("STORAGE_013", "Erro ao criar bucket"),
    STORAGE_MOVE_ERROR("STORAGE_014", "Erro ao mover ficheiro no storage"),
    STORAGE_COPY_ERROR("STORAGE_015", "Erro ao copiar ficheiro no storage"),

    // ========================================================================
    // EMPRESAS (ENT_xxx)
    // ========================================================================
    ENTERPRISE_NOT_FOUND("ENT_001", "Empresa não encontrada"),
    ENTERPRISE_ALREADY_EXISTS("ENT_002", "Empresa já existe"),
    ENTERPRISE_CREATE_ERROR("ENT_003", "Erro ao criar empresa"),
    ENTERPRISE_UPDATE_ERROR("ENT_004", "Erro ao atualizar empresa"),
    ENTERPRISE_DELETE_ERROR("ENT_005", "Erro ao eliminar empresa"),
    ENTERPRISE_INVALID_NAME("ENT_010", "Nome da empresa inválido"),
    ENTERPRISE_INVALID_NIF("ENT_011", "NIF da empresa inválido"),
    ENTERPRISE_INVALID_EMAIL("ENT_012", "Email da empresa inválido"),
    ENTERPRISE_INVALID_PHONE("ENT_013", "Telefone da empresa inválido"),
    ENTERPRISE_HAS_PROPERTIES("ENT_020", "Empresa tem propriedades associadas"),
    ENTERPRISE_HAS_BUILDINGS("ENT_021", "Empresa tem edifícios associados"),
    ENTERPRISE_HAS_USERS("ENT_022", "Empresa tem utilizadores associados"),
    ENTERPRISE_DUPLICATE_NIF("ENT_030", "NIF da empresa já está registado"),
    ENTERPRISE_INACTIVE("ENT_031", "Empresa está inativa"),
    ENTERPRISE_DUPLICATE_SLUG("ENT_032", "Já existe um projeto com esta pasta do vault"),

    // ========================================================================
    // ORÇAMENTO DE CONSTRUÇÃO (BUDGET_xxx)
    // ========================================================================
    BUDGET_ITEM_NOT_FOUND("BUDGET_001", "Rubrica do orçamento não encontrada"),
    BUDGET_CREATE_ERROR("BUDGET_002", "Erro ao criar rubrica"),
    BUDGET_UPDATE_ERROR("BUDGET_003", "Erro ao atualizar rubrica"),
    BUDGET_DELETE_ERROR("BUDGET_004", "Erro ao eliminar rubrica"),
    BUDGET_INVALID_NAME("BUDGET_005", "Descrição da rubrica inválida"),
    BUDGET_ENTERPRISE_NOT_FOUND("BUDGET_006", "Projeto do orçamento não encontrado"),
    BUDGET_PARENT_NOT_FOUND("BUDGET_007", "Rubrica-mãe não encontrada"),
    BUDGET_PARENT_OTHER_ENTERPRISE("BUDGET_008", "A rubrica-mãe pertence a outro projeto"),
    BUDGET_CYCLE("BUDGET_009", "Uma rubrica não pode ficar dentro de si própria"),
    BUDGET_DUPLICATE_CODE("BUDGET_010", "Já existe uma rubrica com este índice neste lote"),
    BUDGET_INVALID_DATES("BUDGET_011", "A data de fim não pode ser anterior à data de início"),
    BUDGET_ITEM_OTHER_ENTERPRISE("BUDGET_012", "Uma rubrica não pode mudar de projeto"),
    BUDGET_ITEM_HAS_EXPENSES("BUDGET_013", "Esta rubrica (ou uma das suas sub-rubricas) tem despesas — mova-as ou apague-as primeiro"),
    BUDGET_ITEM_NOT_DELETED("BUDGET_014", "Esta rubrica não está eliminada"),

    // Lotes — um orçamento por edifício (V39)
    BUDGET_LOT_NOT_FOUND("BUDGET_015", "Lote não encontrado"),
    BUDGET_LOT_DUPLICATE_NAME("BUDGET_016", "Já existe um lote com este nome neste projeto"),
    BUDGET_LOT_HAS_EXPENSES("BUDGET_017", "Este lote tem despesas lançadas nas suas rubricas — mova-as ou apague-as primeiro"),
    BUDGET_PARENT_OTHER_LOT("BUDGET_018", "A rubrica-mãe pertence a outro lote"),
    BUDGET_ITEM_OTHER_LOT("BUDGET_019", "Uma rubrica não pode mudar de lote"),

    // Importação de Excel (BUDGET_02x)
    BUDGET_IMPORT_EMPTY_FILE("BUDGET_020", "Ficheiro de orçamento vazio"),
    BUDGET_IMPORT_INVALID_TYPE("BUDGET_021", "O ficheiro tem de ser um Excel (.xlsx)"),
    BUDGET_IMPORT_READ_ERROR("BUDGET_022", "Não foi possível ler o ficheiro de orçamento"),
    BUDGET_IMPORT_NO_HEADER("BUDGET_023", "Não foi encontrada a linha de cabeçalho (coluna \"Art\" ou \"Rubrica\") no Excel"),
    BUDGET_IMPORT_NO_ROWS("BUDGET_024", "O Excel não tem rubricas para importar"),
    BUDGET_IMPORT_NOT_EMPTY("BUDGET_025", "O lote já tem orçamento — elimine-o antes de importar ou use replace=true"),

    // Exportação para Excel (BUDGET_026-029)
    BUDGET_EXPORT_NO_SHEETS("BUDGET_026", "Escolha pelo menos uma folha para exportar"),
    BUDGET_EXPORT_NO_BUDGET("BUDGET_027", "Esta obra não tem orçamento — só a folha \"Despesas\" pode ser exportada"),
    BUDGET_EXPORT_WRITE_ERROR("BUDGET_028", "Não foi possível gerar o ficheiro Excel"),

    // ========================================================================
    // BACKUPS (BACKUP_xxx)
    // ========================================================================
    BACKUP_NO_SELECTION("BACKUP_001", "Escolha pelo menos um empreendimento ou lote"),
    BACKUP_NO_CONTENT_TYPE("BACKUP_002", "Escolha o Excel, os ficheiros, ou os dois"),
    BACKUP_INVALID_SELECTION("BACKUP_003", "A seleção tem um lote que não pertence à obra, ou a obra e o lote ao mesmo tempo"),
    BACKUP_NOTHING_TO_DOWNLOAD("BACKUP_004", "A seleção não tem nada para descarregar"),

    // ========================================================================
    // DESPESAS DE CONSTRUÇÃO (EXPENSE_xxx)
    // ========================================================================
    EXPENSE_NOT_FOUND("EXPENSE_001", "Despesa não encontrada"),
    EXPENSE_CREATE_ERROR("EXPENSE_002", "Erro ao criar despesa"),
    EXPENSE_UPDATE_ERROR("EXPENSE_003", "Erro ao atualizar despesa"),
    EXPENSE_DELETE_ERROR("EXPENSE_004", "Erro ao eliminar despesa"),
    EXPENSE_INVALID_NAME("EXPENSE_005", "Nome da despesa inválido"),
    EXPENSE_INVALID_PRICE("EXPENSE_006", "Preço da despesa inválido"),
    EXPENSE_BUDGET_ITEM_NOT_FOUND("EXPENSE_007", "Rubrica da despesa não encontrada"),
    EXPENSE_INVOICE_UPLOAD_ERROR("EXPENSE_008", "Erro ao carregar a fatura da despesa"),
    EXPENSE_ITEM_NOT_EXPENSABLE("EXPENSE_009", "Só é possível lançar despesas em rubricas — títulos e notas não aceitam despesas"),
    EXPENSE_ITEM_OTHER_ENTERPRISE("EXPENSE_010", "A rubrica indicada pertence a outro projeto"),

    // ========================================================================
    // FATURAS DE OBRA (INVOICE_xxx)
    // ========================================================================
    INVOICE_NOT_FOUND("INVOICE_001", "Fatura não encontrada"),
    INVOICE_ENTERPRISE_NOT_FOUND("INVOICE_002", "Projeto da fatura não encontrado"),
    INVOICE_UPLOAD_ERROR("INVOICE_003", "Erro ao carregar o ficheiro da fatura"),
    INVOICE_ALREADY_ALLOCATED("INVOICE_004", "Esta fatura já está associada a uma rubrica — desassocie-a primeiro"),
    INVOICE_NOT_ALLOCATED("INVOICE_005", "Esta fatura não está associada a nenhuma rubrica"),
    INVOICE_INCOMPLETE("INVOICE_006", "Preencha a data e o total da fatura antes de a associar a uma rubrica"),
    INVOICE_ITEM_OTHER_ENTERPRISE("INVOICE_007", "A rubrica indicada pertence a outro projeto"),
    INVOICE_QR_UNREADABLE("INVOICE_008", "Não foi possível ler o QR da AT neste documento — os campos têm de ser preenchidos à mão"),
    INVOICE_FILE_UNAVAILABLE("INVOICE_009", "Não foi possível obter o ficheiro original da fatura"),
    INVOICE_DUPLICATE_ATCUD("INVOICE_010", "Já existe uma fatura com este ATCUD neste projeto"),
    INVOICE_DUPLICATE_DOCUMENT("INVOICE_011", "Já existe uma fatura deste fornecedor com este número neste projeto"),
    INVOICE_DUPLICATE_FILE("INVOICE_012", "Este ficheiro já foi carregado — é byte a byte igual a uma fatura existente"),
    INVOICE_SCOPE_NOT_ALLOCATABLE("INVOICE_013", "Só uma fatura de obra pode ser associada a uma rubrica — identifique primeiro a obra"),
    INVOICE_SCOPE_REQUIRES_ENTERPRISE("INVOICE_014", "Uma fatura de obra tem de indicar a obra"),
    INVOICE_SCOPE_FORBIDS_ENTERPRISE("INVOICE_015", "Uma fatura da empresa ou por identificar não pode ter obra"),
    INVOICE_SCOPE_UNKNOWN("INVOICE_016", "Âmbito de fatura desconhecido"),
    INVOICE_STATUS_REQUIRES_NO_DOCUMENT("INVOICE_017", "Uma fatura registada sem ficheiro não pode ficar como arquivada"),
    INVOICE_DOCUMENT_NOT_FOUND("INVOICE_018", "Documento não encontrado nesta fatura"),

    // Pagamentos (fase 2) — o estado da fatura é derivado; estes erros guardam as invariantes
    INVOICE_ALREADY_PAID("INVOICE_019", "Esta fatura já está totalmente paga"),
    INVOICE_PAYMENT_EXCEEDS_NET("INVOICE_020", "O valor a pagar é superior ao que falta liquidar nesta fatura"),
    INVOICE_PAYMENT_SUM_MISMATCH("INVOICE_021",
            "O valor do movimento é superior à soma do que falta pagar nas faturas selecionadas — baixe o valor"),
    INVOICE_PAYMENT_CROSS_ENTERPRISE("INVOICE_022", "Um pagamento agregado só pode juntar faturas da mesma obra"),
    INVOICE_PAYMENT_NOT_FOUND("INVOICE_023", "Pagamento não encontrado"),
    INVOICE_PAYMENT_NO_INVOICES("INVOICE_024", "Indique pelo menos uma fatura para o pagamento"),
    INVOICE_PAYMENT_PROOF_TYPE("INVOICE_025", "A prova de pagamento tem de ser PDF ou imagem"),

    // Notas de crédito (fase 3)
    INVOICE_CREDIT_NOTE_TARGET_NOT_INVOICE("INVOICE_026", "Uma nota de crédito tem de apontar para uma fatura, não para outra nota de crédito"),
    INVOICE_IS_CREDIT_NOTE("INVOICE_027", "As notas de crédito não se pagam — reduzem a fatura a que pertencem"),
    /**
     * Era "a repartição por várias rubricas fica para a fase 4"; a {@code V32}
     * tornou-a possível, e o código passou a significar o que sobrou: a soma das
     * linhas não bate certo com o total do documento.
     */
    INVOICE_SPLIT_SUM_MISMATCH("INVOICE_028", "A repartição por rubricas tem de somar o total da fatura"),

    // Repartição e classificação (fase 4)
    INVOICE_SPLIT_EMPTY("INVOICE_029", "Indique pelo menos uma rubrica para repartir a fatura"),
    INVOICE_SPLIT_DUPLICATE_ITEM("INVOICE_030", "A mesma rubrica aparece duas vezes na repartição"),

    // Transferências e inconsistências (fase 5)
    INVOICE_TRANSFER_TEST_TARGET("INVOICE_031", "Não se transfere uma fatura para uma obra de teste"),
    INVOICE_TRANSFER_SAME_TARGET("INVOICE_032", "A fatura já está neste âmbito"),
    INVOICE_TRANSFER_CREDIT_NOTE("INVOICE_033", "Uma nota de crédito não se transfere sozinha — segue a fatura de origem"),
    INVOICE_INCIDENT_NOT_FOUND("INVOICE_034", "Inconsistência não encontrada"),
    INVOICE_INCIDENT_INVOICE_NOT_FOUND("INVOICE_035", "Uma das faturas indicadas não existe"),
    // Importação da folha "Despesas" do vault (fase 6) — docs/excel-parity.md §9
    INVOICE_IMPORT_EMPTY_FILE("INVOICE_036", "Ficheiro de despesas vazio"),
    INVOICE_IMPORT_INVALID_TYPE("INVOICE_037", "O ficheiro tem de ser um Excel (.xlsx)"),
    INVOICE_IMPORT_READ_ERROR("INVOICE_038", "Não foi possível ler o ficheiro de despesas"),
    INVOICE_IMPORT_NO_SHEET("INVOICE_039", "O Excel não tem a folha esperada (\"Despesas\" numa obra ou na empresa, \"Por identificar\" na quarentena)"),
    INVOICE_IMPORT_NO_HEADER("INVOICE_040", "Não foi encontrada a linha de cabeçalho da tabela de despesas (coluna \"Nº Fatura\")"),
    INVOICE_IMPORT_MISSING_COLUMNS("INVOICE_041", "Faltam colunas obrigatórias na folha de despesas"),
    INVOICE_IMPORT_NO_ROWS("INVOICE_042", "A folha não tem linhas para importar"),
    INVOICE_IMPORT_HAS_ERRORS("INVOICE_043", "A importação tem erros por corrigir no Excel — nada foi gravado"),
    INVOICE_IMPORT_UNANSWERED("INVOICE_044", "Há perguntas da importação por responder — nada foi gravado"),
    INVOICE_IMPORT_TEST_ENTERPRISE("INVOICE_045", "Não se importa a folha de uma obra real para uma obra de teste"),
    INVOICE_IMPORT_TOTALS_MISMATCH("INVOICE_046", "Os totais gravados não batem certo com a folha — a importação foi anulada"),
    // Melhor recusar do que devolver um zip de 22 bytes: um download que "funciona"
    // e vem vazio é mais difícil de perceber do que um erro (visto a 2026-10-02).
    INVOICE_DOCUMENTS_EMPTY_SCOPE("INVOICE_047", "Não há documentos para descarregar neste âmbito"),
    INVOICE_DOCUMENTS_NO_SELECTION("INVOICE_048", "Escolha pelo menos uma fatura na lista"),
    INVOICE_DOCUMENTS_TOO_MANY("INVOICE_049", "Demasiadas faturas selecionadas de uma vez"),
    INVOICE_BUDGET_OTHER_LOT("INVOICE_050", "A rubrica é de outro lote — a fatura já está no lote escolhido"),
    INVOICE_BUDGET_REQUIRED("INVOICE_051", "Escolha primeiro o lote da fatura — a obra tem vários lotes"),
    INVOICE_BUDGET_HAS_ALLOCATIONS("INVOICE_052", "A fatura já tem despesas noutro lote — desfaça a classificação antes de mudar de lote"),
    INVOICE_LOT_RUBRICS_MISSING("INVOICE_053", "Nem todas as rubricas da fatura existem no lote de destino — não dá para as manter"),
    INVOICE_PAYMENT_LIST_EMPTY("INVOICE_054", "Não há faturas aprovadas por pagar com estes filtros"),
    // ========================================================================
    // RECIBOS DE FORNECEDOR (RECEIPT_xxx) — notes/roadmap/recibos.md
    // ========================================================================
    RECEIPT_NOT_FOUND("RECEIPT_001", "Recibo não encontrado"),
    RECEIPT_MIXED_SUPPLIERS("RECEIPT_002", "Um recibo só pode ter faturas do mesmo fornecedor"),
    RECEIPT_DUPLICATE("RECEIPT_003", "Já existe um recibo deste fornecedor com este número"),
    RECEIPT_NO_INVOICES("RECEIPT_004", "Escolha pelo menos uma fatura para o recibo"),
    RECEIPT_CREDIT_NOTE("RECEIPT_005", "Uma nota de crédito não se liga a um recibo"),
    // ========================================================================
    // FOLHA DE CAIXA (CASH_xxx) — notes/roadmap/folha-de-caixa.md
    // O CASH_008 (fatura de outra obra) caiu na revisão de 2026-12-09: associa-se sem exigir obra.
    // ========================================================================
    CASH_SHEET_ALREADY_OPEN("CASH_001", "Este gestor já tem uma folha de caixa aberta"),
    CASH_SHEET_NOT_FOUND("CASH_002", "Folha de caixa não encontrada"),
    CASH_SHEET_CLOSED("CASH_003", "A folha está fechada — reabre-a para alterar despesas ou entradas"),
    CASH_LINE_NOT_FOUND("CASH_004", "Despesa não encontrada"),
    CASH_NOT_SITE_MANAGER("CASH_005", "Esta pessoa não é gestor de obra"),
    CASH_INVOICE_AMOUNT_MISMATCH("CASH_006", "O valor da fatura não é igual ao valor da despesa"),
    CASH_INVOICE_HAS_PAYMENTS("CASH_007", "A fatura já tem pagamentos registados"),
    CASH_INVOICE_ALREADY_LINKED("CASH_009", "A fatura já está associada a outra despesa"),
    CASH_SHEET_REOPEN_NOT_LAST("CASH_010", "Só se pode reabrir a última folha do gestor, e se não houver outra aberta"),
    CASH_PAYMENT_FROM_SHEET("CASH_011", "Este pagamento foi feito pela folha de caixa — desassocia a fatura na folha"),
    CASH_TOP_UP_NOT_FOUND("CASH_012", "Entrada de dinheiro não encontrada"),
    CASH_BUDGET_REQUIRED("CASH_013", "Escolhe o lote — esta obra tem mais de um"),
    CASH_OPENING_BALANCE_LOCKED("CASH_014", "O transporte só se edita na primeira folha do gestor"),
    // ========================================================================
    // FORNECEDORES (SUPPLIER_xxx)
    // ========================================================================
    SUPPLIER_NOT_FOUND("SUPPLIER_001", "Fornecedor não encontrado"),
    SUPPLIER_NIF_ALREADY_EXISTS("SUPPLIER_002", "Já existe um fornecedor com este NIF"),
    SUPPLIER_IBAN_INVALID("SUPPLIER_003", "IBAN inválido — confirme os dígitos"),

    // ========================================================================
    // NOTIFICAÇÕES (NOTIF_xxx)
    // ========================================================================
    // Também é o que se devolve quando a notificação existe mas é de outra
    // pessoa: distinguir "não é tua" de "não existe" diria a um estranho que ela
    // existe.
    NOTIFICATION_NOT_FOUND("NOTIF_001", "Notificação não encontrada"),

    // ========================================================================
    // LOCALIZAÇÕES (LOC_xxx)
    // ========================================================================
    LOCATION_INVALID_NAME("LOC_030", "Nome da localização inválido"),
    LOCATION_INVALID_CODE("LOC_031", "Código da localização inválido"),
    LOCATION_HIERARCHY_ERROR("LOC_032", "Erro na hierarquia de localizações"),
    LOCATION_NOT_FOUND("LOC_034", "Localização não encontrada"),
    LOCATION_LINK_BROKEN("LOC_035", "Link de localização corrompido na base de dados"),
    LOCATION_PRIMARY_REQUIRED("LOC_036", "É necessário marcar uma localização como principal"),

    // ========================================================================
    // AUTENTICAÇÃO (USER_001 a USER_003 - Auth específica)
    // ========================================================================
    USER_001("USER_001", "Credenciais inválidas. Verifica o email e password."),
    USER_002("USER_002", "Token inválido ou expirado. Faz login novamente."),
    USER_003("USER_003", "Sessão expirada. Faz login novamente."),

    // ========================================================================
    // UTILIZADORES (USER_xxx)
    // ========================================================================
    USER_NOT_FOUND("USER_004", "Utilizador não encontrado"),
    USER_ALREADY_EXISTS("USER_005", "Utilizador já existe"),
    USER_CREATE_ERROR("USER_006", "Erro ao criar utilizador"),
    // 007/008 e não 004/005: estes dois colidiam com USER_NOT_FOUND e
    // USER_ALREADY_EXISTS, que são os que o código emite.
    USER_UPDATE_ERROR("USER_007", "Erro ao atualizar utilizador"),
    USER_DELETE_ERROR("USER_008", "Erro ao eliminar utilizador"),
    USER_INVALID_CREDENTIALS("USER_010", "Credenciais inválidas"),
    USER_NOT_AUTHENTICATED("USER_011", "Utilizador não autenticado"),
    USER_TOKEN_EXPIRED("USER_012", "Token expirado"),
    USER_TOKEN_INVALID("USER_013", "Token inválido"),
    USER_SESSION_EXPIRED("USER_014", "Sessão expirada"),
    USER_PROFILE_NOT_FOUND("USER_015", "Perfil do utilizador não encontrado"),
    USER_INSUFFICIENT_PERMISSIONS("USER_020", "Permissões insuficientes"),
    PROFILE_NOT_DELETED("USER_024", "Utilizador não existe ou não está no estado eliminado"),
    PROFILE_CANNOT_BLOCK("USER_028", "Utilizador não pode ser bloqueado (já bloqueado ou eliminado)"),
    PROFILE_CANNOT_UNBLOCK("USER_029", "Utilizador não pode ser desbloqueado (não está bloqueado)"),
    PROFILE_CANNOT_DELETE("USER_033", "Utilizador não pode ser eliminado (já eliminado ou não existe)"),
    PROFILE_CANNOT_DELETE_SELF("USER_036", "Não pode eliminar a sua própria conta"),
    PROFILE_SITE_MANAGER_ROLE_LOCKED("USER_037", "A role Gestor de obra só se dá ao criar um gestor de obra, e não se muda"),
    USER_ROLE_NOT_FOUND("USER_021", "Role do utilizador não encontrado"),
    USER_CANNOT_ACCESS_RESOURCE("USER_022", "Utilizador não pode aceder a este recurso"),
    USER_CANNOT_MODIFY_RESOURCE("USER_023", "Utilizador não pode modificar este recurso"),
    USER_INVALID_EMAIL("USER_030", "Email do utilizador inválido"),
    USER_INVALID_PASSWORD("USER_031", "Password inválida"),
    USER_INVALID_NAME("USER_032", "Nome do utilizador inválido"),
    // 035 e não 033: colidia com PROFILE_CANNOT_DELETE, que é o que o código emite.
    USER_INVALID_PHONE("USER_035", "Telefone do utilizador inválido"),
    USER_DUPLICATE_EMAIL("USER_034", "Email já está registado"),
    USER_INACTIVE("USER_040", "Utilizador inativo"),
    USER_BLOCKED("USER_041", "Utilizador bloqueado"),
    USER_DELETED("USER_042", "Utilizador eliminado"),
    USER_PENDING_VERIFICATION("USER_043", "Utilizador pendente de verificação"),
    USER_ENTERPRISE_NOT_FOUND("USER_050", "Empresa do utilizador não encontrada"),
    USER_HAS_DEPENDENCIES("USER_051", "Utilizador tem dependências associadas"),
    ACCESS_DENIED("USER_025", "Sem permissão para aceder a este recurso"),
    USER_NO_COMPANY("USER_026", "Utilizador não tem empresa associada"),
    INSUFFICIENT_PERMISSIONS("USER_027", "Permissões insuficientes para esta ação"),

    // ========================================================================
    // BASE DE DADOS (DB_xxx)
    // ========================================================================
    DATABASE_ERROR("DB_001", "Erro na base de dados"),
    DATABASE_CONNECTION_ERROR("DB_002", "Erro de conexão à base de dados"),
    DATABASE_CONSTRAINT_VIOLATION("DB_003", "Violação de constraint na base de dados"),
    DATABASE_DUPLICATE_KEY("DB_004", "Chave duplicada na base de dados"),
    DATABASE_FOREIGN_KEY_VIOLATION("DB_005", "Violação de chave estrangeira"),
    DATABASE_TRANSACTION_ERROR("DB_006", "Erro na transação da base de dados"),
    DATABASE_DEADLOCK("DB_007", "Deadlock na base de dados"),
    DATABASE_TIMEOUT("DB_008", "Timeout na base de dados"),
    DATABASE_MIGRATION_ERROR("DB_009", "Erro na migração da base de dados"),

    // ========================================================================
    // PESQUISA/FILTROS (SEARCH_xxx)
    // ========================================================================
    SEARCH_INVALID_QUERY("SEARCH_001", "Query de pesquisa inválida"),
    SEARCH_INVALID_FILTER("SEARCH_002", "Filtro de pesquisa inválido"),
    SEARCH_INVALID_SORT("SEARCH_003", "Ordenação inválida"),
    SEARCH_NO_RESULTS("SEARCH_004", "Sem resultados para a pesquisa"),
    SEARCH_TOO_MANY_RESULTS("SEARCH_005", "Demasiados resultados, refine a pesquisa"),

    // ========================================================================
    // PAGINAÇÃO (PAGE_xxx)
    // ========================================================================
    PAGINATION_INVALID_PAGE("PAGE_001", "Número de página inválido"),
    PAGINATION_INVALID_SIZE("PAGE_002", "Tamanho da página inválido"),
    PAGINATION_OUT_OF_BOUNDS("PAGE_003", "Página fora dos limites"),

    // ========================================================================
    // AUDITORIA / ATIVIDADES (ACTIVITY_xxx)
    // ========================================================================
    ACTIVITY_NOT_FOUND("ACTIVITY_001", "Registo de atividade não encontrado"),
    ACTIVITY_CREATE_ERROR("ACTIVITY_002", "Erro ao criar registo de atividade"),
    ACTIVITY_INVALID_TYPE("ACTIVITY_003", "Tipo de atividade inválido"),
    ACTIVITY_INVALID_ENTITY_TYPE("ACTIVITY_004", "Tipo de entidade inválido"),

    // ========================================================================
    // TAREFAS (TASK_xxx)
    // ========================================================================
    TASK_NOT_FOUND("TASK_001", "Tarefa não encontrada"),
    TASK_ASSIGNEE_NOT_FOUND("TASK_002", "Um ou mais utilizadores atribuídos não foram encontrados"),

    // ========================================================================
    // EMAIL / SMTP (EMAIL_xxx)
    // ========================================================================
    EMAIL_PROVIDER_NOT_FOUND("EMAIL_001", "Provedor de email não encontrado"),
    EMAIL_PROVIDER_NONE_CONFIGURED("EMAIL_002", "Nenhum provedor de email configurado"),
    EMAIL_PROVIDER_INACTIVE("EMAIL_003", "O provedor de email predefinido não está ativo"),
    EMAIL_SEND_FAILED("EMAIL_004", "Falha ao enviar o email"),
    EMAIL_PROVIDER_TEST_FAILED("EMAIL_005", "Falha ao contactar o servidor de email com estas credenciais"),

    // ========================================================================
    // HORÁRIOS DE TRABALHO (SCHED_xxx)
    // ========================================================================
    SCHEDULE_NOT_FOUND("SCHED_001", "Horário não encontrado"),
    SCHEDULE_DUPLICATE_NAME("SCHED_002", "Já existe um horário com este nome"),
    // SCHED_003 não existe: "horário sem dias" é apanhado pelo @NotEmpty do DTO, que
    // devolve erro de campo — mais útil ao frontend do que um código de negócio.
    SCHEDULE_DUPLICATE_WEEKDAY("SCHED_004", "O mesmo dia da semana aparece duas vezes no horário"),
    SCHEDULE_INVALID_HOURS("SCHED_005", "A hora de saída tem de ser depois da hora de entrada"),
    SCHEDULE_BREAK_TOO_LONG("SCHED_006", "A pausa não pode ser igual ou maior que o período de trabalho do dia"),
    SCHEDULE_IN_USE("SCHED_007", "Este horário já esteve atribuído a um funcionário e por isso não pode ser alterado — crie um horário novo e atribua-o a partir da data que quiser"),
    SCHEDULE_NOT_DELETED("SCHED_008", "Este horário não está apagado"),
    SCHEDULE_INVALID_LUNCH("SCHED_009", "O almoço tem de ter início e fim, e ficar dentro do dia de trabalho"),

    // ========================================================================
    // ASSIDUIDADE — emprego e picagens (ATT_xxx)
    // ========================================================================
    EMPLOYMENT_NOT_FOUND("ATT_001", "Este funcionário não tem dados de emprego registados"),
    EMPLOYMENT_ALREADY_EXISTS("ATT_002", "Este funcionário já tem dados de emprego"),
    EMPLOYMENT_TERM_BEFORE_HIRE("ATT_003", "Um período não pode começar antes da data de admissão"),
    EMPLOYMENT_TERM_NOT_AFTER_CURRENT("ATT_004", "O período novo tem de começar depois do que está em vigor"),
    EMPLOYMENT_NO_CURRENT_TERM("ATT_005", "Este funcionário não tem horário atribuído"),
    TIME_ENTRY_NOT_FOUND("ATT_010", "Picagem não encontrada"),
    TIME_ENTRY_OUT_OF_SEQUENCE("ATT_011", "A picagem não encaixa na sequência do dia — uma entrada tem de ser seguida de uma saída"),
    TIME_ENTRY_DUPLICATE_INSTANT("ATT_012", "Já existe uma picagem deste funcionário neste instante"),
    TIME_ENTRY_NOT_DELETED("ATT_013", "Esta picagem não está apagada"),
    TIME_ENTRY_BEFORE_HIRE("ATT_014", "Não se pode registar uma picagem antes da data de admissão do funcionário"),
    CLOCK_CODE_INVALID("ATT_020", "Este QR não é reconhecido. Peça o QR da obra ao encarregado"),
    CLOCK_ENTERPRISE_CLOSED("ATT_021", "Esta obra já não aceita picagens"),
    CLOCK_NOT_EMPLOYED("ATT_022", "Não tem ficha de emprego ativa — fale com o escritório"),
    CLOCK_STALE_DIRECTION("ATT_023", "Esta picagem já tinha sido feita — a página estava desatualizada"),
    CLOCK_TOO_SOON("ATT_024", "Acabou de picar há menos de um minuto"),
    CLOCK_CODE_NOT_CREATED("ATT_025", "Esta obra ainda não tem QR de picagem"),
    CLOCK_CODE_RETIRED("ATT_026", "Este QR foi substituído — use o que está afixado na obra"),
    CLOCK_GPS_OUT_OF_RANGE("ATT_027", "Está fora do raio da obra — aproxime-se ou use o QR"),
    CLOCK_GPS_INACCURATE("ATT_028", "A localização do telemóvel está imprecisa — tente ao ar livre ou use o QR"),
    CLOCK_GPS_DISABLED("ATT_029", "Esta obra não aceita picagem por localização"),
    CLOCK_QR_DISABLED("ATT_030", "Esta obra não aceita picagem por QR — use a localização"),
    CLOCK_GPS_NO_COORDINATES("ATT_031", "A obra não tem coordenadas — defina a localização no mapa primeiro"),
    CLOCK_NO_METHOD("ATT_032", "A obra tem de aceitar pelo menos um método de picagem"),

    // ========================================================================
    // ASSIDUIDADE — feriados e ausências (ABS_xxx)
    // ========================================================================
    HOLIDAY_NOT_FOUND("ABS_001", "Feriado não encontrado"),
    HOLIDAY_DUPLICATE("ABS_002", "Já existe um feriado nesta data para este âmbito"),
    HOLIDAY_MUNICIPALITY_REQUIRED("ABS_003", "Um feriado municipal tem de indicar o concelho"),
    HOLIDAY_MUNICIPALITY_NOT_ALLOWED("ABS_004", "Um feriado nacional não leva concelho"),
    ABSENCE_NOT_FOUND("ABS_010", "Ausência não encontrada"),
    ABSENCE_INVALID_DATES("ABS_011", "A data de fim não pode ser antes da data de início"),
    ABSENCE_HALF_DAY_ON_RANGE("ABS_012", "Meio dia só se aplica a uma ausência de um dia só"),
    ABSENCE_OVERLAPS("ABS_013", "Este funcionário já tem uma ausência marcada que se sobrepõe a estas datas"),
    ABSENCE_ALREADY_DECIDED("ABS_014", "Esta ausência já foi aprovada ou recusada"),
    ABSENCE_NOT_DELETED("ABS_015", "Esta ausência não está anulada"),
    ABSENCE_BEFORE_HIRE("ABS_016", "Não se pode marcar uma ausência antes da data de admissão do funcionário"),
    // ABS_017 fica reservado para "saldo de férias insuficiente": bloquear a marcação por
    // saldo é uma decisão de negócio que ainda não foi tomada. Hoje o saldo pode ficar
    // negativo e mostra-se como está, em vez de recusar algo que o utilizador pode querer.
    ABSENCE_DOCUMENT_NOT_FOUND("ABS_020", "Documento da ausência não encontrado"),
    ABSENCE_DOCUMENT_TYPE("ABS_021", "O justificativo tem de ser um PDF ou uma imagem");

    private final String code;
    private final String defaultMessage;

    // Construtor do enum - privado por padrão
    ErrorCode(String code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }

    public String getCode() {
        return code;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    /**
     * Retorna o ErrorCode correspondente ao código fornecido.
     * Útil para testes e validações.
     * 
     * @param code Código a procurar (ex: "ASSET_001")
     * @return ErrorCode correspondente ou null se não encontrado
     */
    public static ErrorCode fromCode(String code) {
        if (code == null) {
            return null;
        }

        for (ErrorCode errorCode : ErrorCode.values()) {
            if (errorCode.getCode().equals(code)) {
                return errorCode;
            }
        }

        return null;
    }

    /**
     * Verifica se um código existe no enum.
     * 
     * @param code Código a verificar
     * @return true se o código existe, false caso contrário
     */
    public static boolean exists(String code) {
        return fromCode(code) != null;
    }

    /**
     * Retorna todos os códigos de erro.
     * Útil para debugging e testes.
     * 
     * @return Array com todos os ErrorCode
     */
    public static ErrorCode[] getAllCodes() {
        return ErrorCode.values();
    }
}
