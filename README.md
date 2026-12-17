# taskGen

Agenda de estudos para desktop feita em **Java 21 + JavaFX**. Você cria tarefas em poucos cliques, arrasta para um calendário semanal e foca nelas com Pomodoro, Kaizen ou Flowtime. O app sugere no que focar e conclui a tarefa quando a sessão termina.

![Agenda do taskGen](docs/agenda.png)

| Escolher no que focar | Timer | Técnicas |
|---|---|---|
| ![Modal de escolha de tarefa](docs/escolher-tarefa.png) | ![Timer em anel](docs/timer.png) | ![Lista de técnicas com os detalhes](docs/tecnicas.png) |

| Calendário semanal | Perfil e Configurações | Tema escuro |
|---|---|---|
| ![Semana em janela flutuante](docs/semana.png) | ![Perfil com gráfico e configurações](docs/perfil.png) | ![Agenda no tema escuro](docs/agenda-escuro.png) |

## Baixar (Windows, sem instalar Java)

1. Vá em [**Releases**](../../releases/latest) e baixe `taskGen-windows.zip`.
2. Extraia o zip e abra **`taskGen\taskGen.exe`**.

O Java já vem dentro do pacote. Se o Windows mostrar "O Windows protegeu o computador", clique em **Mais informações → Executar assim mesmo** (o app não é assinado digitalmente).

## Como usar

**1. Crie suas tarefas**
- Clique em **+ Nova tarefa** (ou **Ctrl+N**) e escolha com cliques: tipo (Prova, Estudo, Trabalho, Outro), matéria, prioridade e duração. O título é opcional.
- O app sugere o primeiro horário livre ("Sugestão: Qua 2 · 14:00–14:50") e coloca o estudo **antes da prova** da mesma matéria. Clique em **Agendar**.
- Também dá para clicar num horário vazio do calendário para criar a tarefa exatamente ali.

![Nova tarefa rápida](docs/nova-tarefa.png)

**2. Organize o dia e a semana**
- A tela inicial (**Lista**) mostra as tarefas de hoje, as sem horário e os próximos prazos. Marque a caixinha para concluir; clique na linha para editar.
- **Semana**, o ícone de expandir e os dias do mini calendário abrem a semana numa janela sobre a Agenda (feche no X, com Esc ou clicando fora). Nela:
- **Arraste** um bloco para outro dia ou horário (encaixa a cada 15 min).
- **Puxe a borda de baixo** do bloco para mudar a duração.
- **Clique** no bloco para editar ou excluir; **botão direito** marca como concluída.
- A lista **Sem horário** (à esquerda) mostra o que ainda não tem horário. Arraste de lá para o calendário, ou solte nela para tirar do calendário.

**3. Foque**
- Na aba **Técnicas**, escolha uma técnica e clique em **Usar**. O app mostra as **3 tarefas mais indicadas** para ela, com o motivo ("Prioridade alta", "Prova de Cálculo em 2 dias", "Adiada há 4 dias"…).
- Escolha uma (ou **Sem tarefa, só focar**) e clique em **Começar**: o timer já abre rodando.
- Atalho: nas tarefas de **Estudo** (na lista ou no calendário), o botão de play começa o foco direto.

**4. Conclua**
- No fim do bloco toca um som e o app pergunta: **Sim, concluir**, **Mais um ciclo** ou **Depois** (sem resposta em 30 s, fica "Depois").
- Ao concluir, a tarefa é riscada no calendário e aparece um aviso com **Desfazer** (ou **Ctrl+Z**) e a próxima sugestão.
- "Foco hoje", o streak do Kaizen e as barrinhas de cada dia se atualizam na hora.

**5. Acompanhe no Perfil**
- Clique no seu nome, no rodapé da barra lateral.
- Veja horas focadas, média por dia, tarefas concluídas, sua sequência de dias e um gráfico dos últimos 14 dias com a linha da meta.
- No histórico de **Tarefas concluídas** dá para filtrar por matéria, buscar e **Reabrir** uma tarefa.
- Em **Configurações**: tema claro ou escuro, seu nome, o horário do calendário (ex.: 08:00–22:00), a meta diária de foco, esconder sábado e domingo e o som do timer. Tudo reflete na hora na Agenda.

**Dica:** clique no lápis do Perfil para dizer como quer ser chamado.

### Atalhos

| Tecla | Ação |
|---|---|
| Ctrl+N | Nova tarefa rápida |
| Ctrl+Z | Desfazer a última conclusão |
| Tab / setas / 1–4 | Navegar e escolher no modal de nova tarefa |
| ↑ ↓ / Enter / Esc | Escolher tarefa, começar, cancelar |

## Funcionalidades

- **Nova tarefa rápida** com chips, título automático ("Estudo · Cálculo"), técnica automática para estudo (até 50 min → Pomodoro; mais longo → Flowtime) e horário sugerido pelo agendador:
  - prioridade Alta → o quanto antes;
  - Média → hoje, se couber;
  - Baixa → o dia mais vazio da semana.
- **Calendário semanal** com arrastar e soltar fluido, prévia do encaixe, redimensionamento, rolagem automática, linha da hora atual e cores por tipo (Prova, Apresentação, Estudo, Lembrete).
  - mostra só o horário escolhido nas Configurações (padrão 08:00–22:00) e estica as horas para caber na tela;
  - tarefas fora desse horário não somem: um marcador discreto ("1 antes das 08:00") no topo ou no rodapé da coluna abre a grade temporariamente;
  - opção de esconder sábado e domingo (5 colunas);
  - o agendador e o Criador rápido sugerem horários dentro desse intervalo.
- **Visual limpo:** fundo único com linhas de 1px, ícones de linha, só horas cheias na grade, blocos com fundo suave na cor da tarefa e uma barra lateral na cor cheia.
- **Tema claro e escuro:** troca na hora em Perfil → Configurações (fica salvo em `config.json`).
- **Cor personalizada:** escolha uma de 4 cores (ou o padrão do tipo) no Criador rápido, na edição ou no botão direito do bloco → *Cor*. O bloco usa a cor num fundo suave com uma barra lateral na cor cheia.
- **Menu do botão direito** em blocos e tarefas da lista: Concluir/Reabrir, Cor, Editar, Excluir.
- **Preparação automática:** ao criar uma Prova, Apresentação ou Trabalho, o app cria as sessões de estudo antes do evento (1–3 sessões, 25 min a 1h30, começando 1–3 dias antes), em dias diferentes e sem sobrepor nada, com prévia ("Vou criar 2 sessões de estudo: Qua 14:00 e Qui 09:00").
  - o evento mostra "1/2 preparações" e, ao concluir todas, "Preparado";
  - as sessões mostram "Prepara: evento" — clique para ir até ele;
  - mover o evento oferece reagendar as sessões; excluir pergunta se elas vão junto;
  - no diálogo do evento: lista das preparações e "+ Adicionar preparação".
- **Agenda do dia:** tarefas de hoje, sem horário e próximos prazos; ao lado, o mês, o foco de hoje com a meta, a sequência do Kaizen e as matérias.
- **Perfil:** avatar, "Estudando desde…", horas focadas, média por dia, concluídas e sequência; técnica favorita, matéria mais estudada, melhor dia da semana e horário de mais foco; gráfico dos últimos 14 dias; histórico de concluídas agrupado por dia (Hoje, Ontem, data) com filtro, busca, "Reabrir" e "Carregar mais".
- **Sugestão de tarefa por técnica**, com pontuação:
  - prioridade, data e provas próximas da mesma matéria;
  - tarefas em andamento;
  - regras próprias de cada técnica.
- **Três técnicas de foco:**
  - **Pomodoro:** 25 min de foco e 5 de pausa; a cada 4 ciclos, pausa longa de 15 min.
  - **Kaizen:** meta de 5 min que sobe 1 min a cada dia seguido cumprido.
  - **Flowtime:** foque o quanto quiser; a pausa é proporcional (até 25 min → 5; 25–50 → 8; mais de 50 → 15).
- **Histórico de sessões:**
  - toda sessão é salva com técnica, minutos e resultado;
  - Resetar no meio registra a sessão como interrompida;
  - a tela Técnicas mostra as sessões de hoje de cada uma, e o Timer lista todas com o total.
- **Alerta sonoro:** acorde de 3 notas no fim do foco e 2 notas suaves no fim da pausa, com notificação do sistema se a janela estiver em segundo plano. Na aba Timer, o sino liga/desliga e um slider ajusta o volume (as barrinhas do sino acompanham). `-Dtaskgen.silencioso=true` desliga som e notificações.

## Rodar a partir do código

Pré-requisitos: **JDK 21+** e **Maven 3.8+**.

```bash
git clone <url-deste-repositorio>
cd TaskGen
mvn javafx:run
```

- Testes: `mvn test` (131 testes JUnit).
- **Modo de teste do timer** (25 min passam em 10 s):
  - Git Bash, Linux ou macOS: `TASKGEN_DEV=1 mvn javafx:run`
  - PowerShell: `$env:TASKGEN_DEV=1; mvn javafx:run`

### Gerar o .exe (Windows)

Precisa do **JDK 21+** (o `jpackage` vem nele) e do **Maven** no PATH. Na raiz do projeto, depois de cada atualização:

```powershell
.\build-exe.bat
```

O script:
1. fecha o `taskGen.exe` se estiver aberto;
2. apaga a pasta `dist\` inteira (versões antigas);
3. roda `mvn clean package` (compila e passa os testes);
4. gera com o `jpackage` o app com o Java embutido.

Resultado:
- `dist\taskGen\taskGen.exe`: o app (o caminho é sempre o mesmo, então um atalho para ele continua valendo);
- `dist\taskGen-windows.zip`: a mesma pasta compactada, para compartilhar.

A versão vem da `<version>` do `pom.xml` e aparece no título da janela ("taskGen 1.2.0") e no topo do Perfil. Mude ela no `pom.xml` antes de gerar uma versão nova.

Para um instalador `.exe` (com atalho no menu Iniciar), use `.\empacotar.ps1 -Tipo exe`. Ele precisa do [WiX Toolset 3](https://wixtoolset.org/).

## Stack

- **Java 21** e **JavaFX 21**: interface, animações e arrastar e soltar feitos à mão.
- [**AtlantaFX**](https://github.com/mkpaz/atlantafx) (PrimerLight/PrimerDark), com tema próprio em CSS.
- **[Poppins](https://github.com/itfoundry/Poppins)** embutida em `resources/fonts` (licença OFL, no mesmo diretório). A variante "Poppins Tabular" é a Poppins com os dígitos na mesma largura, para o timer e os horários.
- **Gson**: persistência em JSON, com `TypeAdapter` para `LocalDate`, `LocalTime` e `LocalDateTime`.
- [**Ikonli**](https://kordamp.org/ikonli/) (Feather): ícones.
- **JUnit 5**: testes do agendador, das sugestões, das sessões e da persistência.
- **Maven** com `javafx-maven-plugin`, e **jpackage** para o executável.

## Seus dados

Tudo fica no seu computador, em `~/.taskgen/` (no Windows, `%USERPROFILE%\.taskgen\`). Não há servidor nem conta.

| Arquivo | Conteúdo |
|---|---|
| `tarefas.json` | tarefas e eventos |
| `materias.json` | matérias cadastradas |
| `sessoes.json` | sessões de foco |
| `progresso.json` | resumo: streak do Kaizen e minutos por dia |
| `config.json` | nome, horário do calendário, meta diária, esconder fim de semana, tema, som ligado e volume |

- Salva na hora a cada mudança, com gravação atômica (o JSON nunca fica pela metade).
- Se um arquivo estiver corrompido, o app abre com a lista vazia e guarda uma cópia como `nome.json.corrompido-<data>`.
- O acesso passa pela interface `Repositorio<T>`, então trocar JSON por SQLite exige só uma nova implementação.

## Estrutura

```
src/main/java/com/apptarefas/
├── App.java, Launcher.java    # janela, abas e atalhos / ponto de entrada do executável
├── model/                     # Lembrete (tarefa), SessaoFoco, Sugestao, Progresso, enums
├── persistencia/              # Repositorio<T>, JsonRepositorio, ArquivoJson, Json, Armazenamento
├── service/                   # regras de negócio, testáveis sem JavaFX
│   ├── LembreteService        # tarefas, concluir/desfazer, cor, vínculo com preparações
│   ├── PreparacaoService      # planeja as sessões de estudo antes de um evento
│   ├── Cores                  # paleta e contraste do texto
│   ├── SchedulerService       # próximo horário livre (dentro do horário do calendário)
│   ├── EstatisticasService    # números do Perfil (horas, médias, sequências, histórico)
│   ├── ConfiguracaoService    # config.json: nome, horário, meta, fim de semana
│   ├── SugestaoService        # pontuação das tarefas por técnica
│   ├── SessaoService          # sessões, minutos do dia, streak do Kaizen
│   ├── TimerService           # relógio das técnicas, avisa o fim de cada bloco
│   └── MateriaService, SomService
└── view/                      # telas: AgendaTab, CalendarioTab (na JanelaSemana), TimerTab, TecnicasTab, PerfilTab, modais, FluxoFoco
```

## Transparência

O visual foi prototipado no **[Lovable](https://lovable.dev)** e depois recriado em JavaFX. O código foi desenvolvido com a ajuda do **[Claude](https://claude.ai)** (Anthropic). Eu defini as funcionalidades, revisei, testei e ajustei o resultado.

## Licença

[MIT](LICENSE)
