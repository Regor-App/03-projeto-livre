package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

final class OnboardingView extends VBox {
    private static final int STEPS = 8;
    private final SupabaseOnboarding api;
    private final Runnable completed, logout;
    private final TextField name = new TextField();
    private final TextField birthday = new TextField();
    private final ToggleGroup gender = new ToggleGroup();
    private final ToggleGroup goal = new ToggleGroup();
    private final Map<String,ToggleButton> habits = new LinkedHashMap<>();
    private final Map<String,ToggleButton> interests = new LinkedHashMap<>();
    private final FlowPane genderChoices = new FlowPane(10,10);
    private final FlowPane goalChoices = new FlowPane(10,10);
    private final List<String> photos = new ArrayList<>();
    private final GridPane previews = new GridPane();
    private final Label photoCount = new Label();
    private final ScrollPane scroll = new ScrollPane();
    private final Button skip = new Button("Pular");
    private final VBox panel = new VBox(16);
    private final Label counter = new Label();
    private final Label title = new Label();
    private final Label description = new Label();
    private final ProgressBar progress = new ProgressBar();
    private final InlineStatus status = new InlineStatus();
    private final Button back = new Button("‹");
    private final Button next = new Button("Continuar");
    private final Button exit = new Button("Sair da conta");
    private int step;
    private boolean busy;

    OnboardingView(SupabaseOnboarding api, Runnable completed, Runnable logout) {
        super(18);
        this.api=api;
        this.completed=completed;
        this.logout=logout;
        setAlignment(Pos.TOP_CENTER);
        setPadding(new Insets(28, 36, 24, 36));
        setMaxWidth(680);
        setMaxHeight(Double.MAX_VALUE);
        getStyleClass().add("onboarding");
        counter.getStyleClass().add("onboarding-caption");
        progress.getStyleClass().add("onboarding-progress");
        progress.setMaxWidth(300);
        progress.setPrefWidth(220);
        title.getStyleClass().add("onboarding-title");
        title.setWrapText(true);
        description.getStyleClass().add("onboarding-description");
        description.setWrapText(true);
        panel.setMaxWidth(Double.MAX_VALUE);
        name.setPromptText("Nome de exibição");
        birthday.setPromptText("DD/MM/AAAA");
        birthday.setAccessibleText("Data de nascimento: digite oito números, dia, mês e ano.");
        birthday.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) return change;
            var edit = BirthDateInput.edit(change.getControlText(), change.getRangeStart(),
                change.getRangeEnd(), change.getText(), change.getControlCaretPosition());
            if (edit == null) return null;
            change.setRange(0, change.getControlText().length());
            change.setText(edit.text());
            change.selectRange(edit.caret(), edit.caret());
            return change;
        }));
        name.textProperty().addListener((obs, old, value) -> { if (step == 0 && !busy) status.clear(); });
        birthday.textProperty().addListener((obs, old, value) -> { if (step == 1 && !busy) status.clear(); });
        name.setOnAction(event -> { if (step == 0) advance(); });
        birthday.setOnAction(event -> { if (step == 1) advance(); });
        singleChoices(gender,genderChoices,new Option("not_specified","Prefiro não informar"),new Option("woman","Mulher"),
            new Option("man","Homem"),new Option("nonbinary","Não binário"),new Option("other","Outro"));
        singleChoices(goal,goalChoices,new Option("friendship","Novas amizades"),new Option("study","Colegas de estudo"),
            new Option("communities","Comunidades e projetos"),new Option("undecided","Ainda não sei"));
        goal.selectToggle(goal.getToggles().getLast());
        previews.setHgap(12);
        previews.setVgap(12);
        for(int i=0;i<3;i++){
            var column=new ColumnConstraints();
            column.setPercentWidth(100.0/3);
            column.setHgrow(Priority.ALWAYS);
            previews.getColumnConstraints().add(column);
        }
        photoCount.getStyleClass().add("onboarding-caption");
        addChoices(habits,new String[][]{{"reading","Ler"},{"studying","Estudar"},{"sports","Praticar esportes"},
            {"creative","Atividades criativas"},{"games","Jogar"},{"outdoors","Atividades ao ar livre"}});
        addChoices(interests,new String[][]{{"technology","Tecnologia"},{"music","Música"},{"movies","Filmes e séries"},
            {"books","Livros"},{"games","Jogos"},{"art","Arte"},{"sports","Esportes"},{"science","Ciência"},
            {"nature","Natureza"},{"languages","Idiomas"}});
        back.getStyleClass().add("onboarding-back");
        back.setAccessibleText("Voltar");
        next.getStyleClass().add("onboarding-next");
        next.setMaxWidth(Double.MAX_VALUE);
        exit.getStyleClass().add("onboarding-link");
        skip.getStyleClass().add("onboarding-link");
        skip.setOnAction(event->skipStep());
        habits.values().forEach(button->button.selectedProperty().addListener((obs,oldValue,newValue)->updateNext()));
        interests.values().forEach(button->button.selectedProperty().addListener((obs,oldValue,newValue)->updateNext()));
        back.setOnAction(event->{if(!busy && step>0){step--;render();}});
        next.setOnAction(event->advance());
        exit.setOnAction(event->{if(!busy)logout.run();});
        var left=new StackPane(back);
        left.setMinWidth(64);
        left.setAlignment(Pos.CENTER_LEFT);
        var right=new StackPane(skip);
        right.setMinWidth(64);
        right.setAlignment(Pos.CENTER_RIGHT);
        var meter=new VBox(5,progress,counter);
        meter.setAlignment(Pos.CENTER);
        HBox.setHgrow(meter,Priority.ALWAYS);
        var header=new HBox(8,left,meter,right);
        header.setAlignment(Pos.CENTER);
        var content=new VBox(16,title,description,panel);
        content.setFillWidth(true);
        content.setPadding(new Insets(18,4,20,4));
        scroll.setContent(content);
        scroll.getStyleClass().add("onboarding-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setMinHeight(0);
        VBox.setVgrow(scroll,Priority.ALWAYS);
        var footer=new VBox(10,status,next,exit);
        footer.setAlignment(Pos.CENTER);
        footer.getStyleClass().add("onboarding-footer");
        getChildren().addAll(header,scroll,footer);
        render();
    }

    private static void singleChoices(ToggleGroup group,FlowPane pane,Option... options){
        for(var option:options){
            var button=new ToggleButton(option.label());
            button.getStyleClass().add("onboarding-chip");
            button.setUserData(option);
            button.setToggleGroup(group);
            pane.getChildren().add(button);
        }
        group.selectToggle(group.getToggles().getFirst());
        group.selectedToggleProperty().addListener((obs,previous,current)->{
            if(current==null && previous!=null)group.selectToggle(previous);
        });
    }

    private static Option option(ToggleGroup group){
        return (Option)group.getSelectedToggle().getUserData();
    }

    private static void addChoices(Map<String,ToggleButton> target,String[][] values) {
        for(var value:values){
            var button=new ToggleButton(value[1]);
            button.getStyleClass().add("onboarding-chip");
            target.put(value[0],button);
        }
    }

    private static List<String> selected(Map<String,ToggleButton> values) {
        return values.entrySet().stream().filter(entry->entry.getValue().isSelected()).map(Map.Entry::getKey).toList();
    }

    private static Node group(String heading,Map<String,ToggleButton> values,String... keys) {
        var title=new Label(heading);
        title.getStyleClass().add("onboarding-section");
        title.setWrapText(true);
        var box=new FlowPane(10,10);
        for(String key:keys)box.getChildren().add(values.get(key));
        var section=new VBox(12,title,box);
        section.getStyleClass().add("onboarding-group");
        return section;
    }

    private void updateNext(){
        next.setText(switch(step){
            case 4 -> "Próxima · "+selected(habits).size()+"/6";
            case 5 -> "Próxima · "+selected(interests).size()+"/10";
            case 6 -> "Próxima · "+photos.size()+"/5";
            case 7 -> "Concluir perfil";
            default -> "Próxima";
        });
    }

    private void skipStep(){
        if(busy||step<2||step>6)return;
        switch(step){
            case 2 -> gender.selectToggle(gender.getToggles().getFirst());
            case 3 -> goal.selectToggle(goal.getToggles().getLast());
            case 4 -> habits.values().forEach(button->button.setSelected(false));
            case 5 -> interests.values().forEach(button->button.setSelected(false));
            case 6 -> photos.clear();
            default -> {}
        }
        advance();
    }

    private void render() {
        status.clear();
        counter.setText("ETAPA " + (step + 1) + " DE " + STEPS);
        progress.setProgress((step+1.0)/STEPS);
        panel.getChildren().clear();
        back.setDisable(step==0);
        skip.setVisible(step>=2 && step<=6);
        skip.setManaged(skip.isVisible());
        skip.setDisable(busy);
        updateNext();
        scroll.setVvalue(0);
        switch(step) {
            case 0 -> screen("Qual é o seu nome?","Use um nome de exibição. Não é necessário informar seu nome completo.",name);
            case 1 -> screen("Quando é seu aniversário?","Digite apenas os números. As barras aparecem automaticamente. A data fica privada e é usada para calcular a idade e verificar a elegibilidade.",birthday);
            case 2 -> screen("Como você se identifica?","Opcional. Esta informação fica privada.",genderChoices);
            case 3 -> screen("O que você está procurando?","Escolha o que deseja encontrar no Regor.",goalChoices);
            case 4 -> screen("Vamos falar sobre seus hábitos, "+name.getText().strip(),"Selecione as atividades que fazem parte da sua rotina.",
                group("Como você passa seu tempo?",habits,"reading","studying","creative","games"),
                group("Você gosta de se movimentar?",habits,"sports","outdoors"));
            case 5 -> screen("O que você curte?","Escolha até dez interesses. Você pode pular esta etapa.",
                group("Tecnologia e aprendizado",interests,"technology","science","languages"),
                group("Entretenimento e cultura",interests,"music","movies","books","games","art"),
                group("Esportes e natureza",interests,"sports","nature"));
            case 6 -> {
                refreshPhotos();
                screen("Adicione suas fotos recentes","Até cinco imagens opcionais. Use somente fotos que você tem autorização para compartilhar.",previews,photoCount);
            }
            case 7 -> {
                int years=SupabaseOnboarding.age(BirthDateInput.parse(birthday.getText()),LocalDate.now());
                var summary=new Label(name.getText().strip()+" · "+years+" anos\n"+option(goal).label()
                    +"\n"+selected(interests).size()+" interesses · "+photos.size()+" fotos");
                summary.setWrapText(true);
                summary.getStyleClass().add("onboarding-section");
                screen("Tudo pronto para começar?","Revise suas informações. O perfil começa oculto em Descobrir. Você pode decidir compartilhar depois, nas configurações do perfil.",summary);
            }
            default -> throw new IllegalStateException();
        }
        if(step==0 || step==1){
            var field=step==0?name:birthday;
            Platform.runLater(()->{if(field.getScene()!=null && panel.getChildren().contains(field)){field.requestFocus();field.positionCaret(field.getLength());}});
        }
    }

    private void screen(String heading,String lead,Node... nodes) {
        title.setText(heading);
        description.setText(lead);
        panel.getChildren().setAll(nodes);
    }

    private void advance() {
        if(busy)return;
        try {
            if(step==0 && !AuthValidation.isDisplayName(name.getText().strip()))
                throw new IllegalArgumentException("Use um nome com 1 a 60 caracteres.");
            if(step==1)SupabaseOnboarding.age(BirthDateInput.parse(birthday.getText()),LocalDate.now());
            if(step<STEPS-1){step++;render();return;}
            // Validate before disabling controls, including on a retry after a failed save.
            var birth=BirthDateInput.parse(birthday.getText());
            SupabaseOnboarding.age(birth,LocalDate.now());
            if(!AuthValidation.isDisplayName(name.getText().strip()))
                throw new IllegalArgumentException("Use um nome com 1 a 60 caracteres.");
            setBusy(true);
            status.loading("Criando seu perfil…");
            api.finish(name.getText().strip(),birth,
                option(gender).code(),option(goal).code(),selected(habits),selected(interests),List.copyOf(photos))
                .whenComplete((unused,error)->Platform.runLater(()->{
                    setBusy(false);
                    if(error==null)completed.run();
                    else status.error(FriendCard.message(error));
                }));
        } catch(java.time.DateTimeException error) {
            setBusy(false);
            status.error("Informe uma data válida com oito números (DDMMAAAA).");
        } catch(IllegalArgumentException error) {
            setBusy(false);
            status.error(error.getMessage());
        } catch(RuntimeException error) {
            setBusy(false);
            status.error("Não foi possível continuar. Tente novamente.");
        }
    }

    private void choosePhoto(int slot) {
        if(busy)return;
        if(slot<0 || slot>photos.size() || slot>=5)return;
        var chooser=new FileChooser();
        chooser.setTitle("Selecionar imagem");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imagens JPEG e PNG","*.jpg","*.jpeg","*.png","*.JPG","*.JPEG","*.PNG"));
        var file=chooser.showOpenDialog(getScene().getWindow());
        if(file==null)return;
        setBusy(true);
        status.loading("Preparando foto…");
        CompletableFuture.supplyAsync(()->{
            try{return PhotoCodec.encode(file.toPath());}
            catch(Exception error){throw new IllegalStateException("Escolha uma imagem JPEG ou PNG válida.",error);}
        }).whenComplete((photo,error)->Platform.runLater(()->{
            setBusy(false);
            if(error!=null){status.error(FriendCard.message(error));return;}
            if(slot<photos.size())photos.set(slot,photo);else photos.add(photo);
            refreshPhotos();
            status.clear();
        }));
    }

    private void refreshPhotos() {
        previews.getChildren().clear();
        for(int i=0;i<5;i++){
            final int index=i;
            var tile=new StackPane();
            tile.getStyleClass().add("onboarding-photo");
            tile.setMinHeight(136);
            tile.setPrefHeight(160);
            tile.setMaxWidth(Double.MAX_VALUE);
            var photo=new ImageView();
            photo.setFitWidth(104);
            photo.setFitHeight(128);
            photo.setPreserveRatio(true);
            if(i<photos.size()){
                try{photo.setImage(new Image(new ByteArrayInputStream(PhotoCodec.validated(photos.get(i))),104,128,true,true));}
                catch(Exception ignored){}
                tile.getChildren().add(photo);
            }
            var caption=new Label(i==0?"Principal":"Foto "+(i+1));
            caption.getStyleClass().add("onboarding-photo-label");
            StackPane.setAlignment(caption,Pos.BOTTOM_CENTER);
            StackPane.setMargin(caption,new Insets(8));
            tile.getChildren().add(caption);
            var add=new Button(i<photos.size()?"↻":"+");
            add.getStyleClass().add("onboarding-photo-action");
            add.setAccessibleText((i<photos.size()?"Substituir":"Adicionar")+" foto "+(i+1));
            add.setDisable(i>photos.size());
            add.setOnAction(event->choosePhoto(index));
            StackPane.setAlignment(add,Pos.TOP_RIGHT);
            StackPane.setMargin(add,new Insets(6));
            tile.getChildren().add(add);
            if(i<photos.size()){
                var remove=new Button("×");
                remove.getStyleClass().add("onboarding-photo-action");
                remove.setAccessibleText("Remover foto "+(i+1));
                remove.setOnAction(event->{if(!busy){photos.remove(index);refreshPhotos();}});
                StackPane.setAlignment(remove,Pos.TOP_LEFT);
                StackPane.setMargin(remove,new Insets(6));
                tile.getChildren().add(remove);
            }
            previews.add(tile,i%3,i/3);
        }
        photoCount.setText(photos.size()+" / 5 fotos · A primeira é a principal. Você pode continuar sem fotos.");
        photoCount.setWrapText(true);
        updateNext();
    }

    private void setBusy(boolean value) {
        busy=value;
        panel.setDisable(value);
        back.setDisable(value||step==0);
        next.setDisable(value);
        exit.setDisable(value);
        skip.setDisable(value);
    }

    private record Option(String code,String label) {
        @Override public String toString(){return label;}
    }
}
