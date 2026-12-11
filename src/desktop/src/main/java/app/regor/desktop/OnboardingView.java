package app.regor.desktop;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

final class OnboardingView extends VBox {
    private static final int STEPS = 8;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private final SupabaseOnboarding api;
    private final Runnable completed, logout;
    private final TextField name = new TextField();
    private final TextField birthday = new TextField();
    private final ComboBox<Option> gender = new ComboBox<>();
    private final ComboBox<Option> goal = new ComboBox<>();
    private final Map<String,CheckBox> habits = new LinkedHashMap<>();
    private final Map<String,CheckBox> interests = new LinkedHashMap<>();
    private final List<String> photos = new ArrayList<>();
    private final FlowPane previews = new FlowPane(8,8);
    private final VBox panel = new VBox(16);
    private final Label counter = new Label();
    private final Label title = new Label();
    private final Label description = new Label();
    private final ProgressBar progress = new ProgressBar();
    private final InlineStatus status = new InlineStatus();
    private final Button back = new Button("Voltar");
    private final Button next = new Button("Continuar");
    private final Button exit = new Button("Sair da conta");
    private int step;
    private boolean busy;

    OnboardingView(SupabaseOnboarding api, Runnable completed, Runnable logout) {
        super(18);
        this.api=api;
        this.completed=completed;
        this.logout=logout;
        setAlignment(Pos.CENTER);
        setPadding(new Insets(30));
        setMaxWidth(640);
        getStyleClass().add("profile-form");
        var brand=RegorLogo.dark(64);
        counter.getStyleClass().add("page-lead");
        progress.setMaxWidth(Double.MAX_VALUE);
        title.getStyleClass().add("page-title");
        title.setWrapText(true);
        description.getStyleClass().add("page-lead");
        description.setWrapText(true);
        panel.setMaxWidth(Double.MAX_VALUE);
        name.setPromptText("Nome de exibição");
        birthday.setPromptText("DD/MM/AAAA");
        gender.getItems().addAll(new Option("not_specified","Prefiro não informar"),new Option("woman","Mulher"),
            new Option("man","Homem"),new Option("nonbinary","Não binário"),new Option("other","Outro"));
        gender.getSelectionModel().selectFirst();
        goal.getItems().addAll(new Option("friendship","Novas amizades"),new Option("study","Colegas de estudo"),
            new Option("communities","Comunidades e projetos"),new Option("undecided","Ainda não sei"));
        goal.getSelectionModel().selectFirst();
        gender.setMaxWidth(Double.MAX_VALUE);
        goal.setMaxWidth(Double.MAX_VALUE);
        addChoices(habits,new String[][]{{"reading","Ler"},{"studying","Estudar"},{"sports","Praticar esportes"},
            {"creative","Atividades criativas"},{"games","Jogar"},{"outdoors","Atividades ao ar livre"}});
        addChoices(interests,new String[][]{{"technology","Tecnologia"},{"music","Música"},{"movies","Filmes e séries"},
            {"books","Livros"},{"games","Jogos"},{"art","Arte"},{"sports","Esportes"},{"science","Ciência"},
            {"nature","Natureza"},{"languages","Idiomas"}});
        back.getStyleClass().add("secondary-button");
        next.getStyleClass().add("profile-save");
        exit.getStyleClass().add("secondary-button");
        back.setOnAction(event->{if(!busy && step>0){step--;render();}});
        next.setOnAction(event->advance());
        exit.setOnAction(event->{if(!busy)logout.run();});
        var spacer=new Region();
        HBox.setHgrow(spacer,Priority.ALWAYS);
        var controls=new HBox(10,back,spacer,next);
        controls.setAlignment(Pos.CENTER);
        getChildren().addAll(brand,counter,progress,title,description,panel,status,controls,exit);
        render();
    }

    private static void addChoices(Map<String,CheckBox> target,String[][] values) {
        for(var value:values) target.put(value[0],new CheckBox(value[1]));
    }

    private static List<String> selected(Map<String,CheckBox> values) {
        return values.entrySet().stream().filter(entry->entry.getValue().isSelected()).map(Map.Entry::getKey).toList();
    }

    private static Node choices(Map<String,CheckBox> values) {
        var box=new FlowPane(12,12);
        box.getChildren().addAll(values.values());
        return box;
    }

    private void render() {
        status.clear();
        counter.setText("Etapa "+(step+1)+" de "+STEPS);
        progress.setProgress((step+1.0)/STEPS);
        panel.getChildren().clear();
        back.setDisable(step==0);
        next.setText(step==STEPS-1?"Concluir perfil":"Continuar");
        switch(step) {
            case 0 -> screen("Qual é o seu nome?","Use um nome de exibição. Não é necessário informar seu nome completo.",name);
            case 1 -> screen("Quando é seu aniversário?","A data é privada e será usada apenas para calcular sua idade no seu perfil.",birthday);
            case 2 -> screen("Como você se identifica?","Opcional. Esta informação fica privada.",gender);
            case 3 -> screen("O que você está procurando?","Escolha seu objetivo no Regor, voltado a amizades e atividades em comum.",goal);
            case 4 -> screen("Quais são seus hábitos?","Marque as atividades que fazem parte da sua rotina, ou continue sem selecionar.",choices(habits));
            case 5 -> screen("O que você curte?","Escolha seus interesses. Você pode continuar sem selecionar.",choices(interests));
            case 6 -> {
                var add=new Button("Adicionar foto");
                add.getStyleClass().add("secondary-button");
                add.setOnAction(event->choosePhoto());
                refreshPhotos();
                screen("Adicione fotos recentes","Opcional: até cinco imagens que você tenha autorização para usar. Elas ficam privadas até você decidir compartilhar o perfil.",previews,add);
            }
            case 7 -> {
                int years=SupabaseOnboarding.age(LocalDate.parse(birthday.getText().strip(),DATE),LocalDate.now());
                var summary=new Label(name.getText().strip()+" · "+years+" anos\n"+goal.getValue().label()
                    +"\n"+selected(interests).size()+" interesses · "+photos.size()+" fotos");
                summary.setWrapText(true);
                summary.getStyleClass().add("section-title");
                screen("Tudo pronto para começar?","Revise suas informações. O perfil começa oculto em Descobrir. Você pode decidir compartilhar depois, nas configurações do perfil.",summary);
            }
            default -> throw new IllegalStateException();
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
            if(step==1)SupabaseOnboarding.age(LocalDate.parse(birthday.getText().strip(),DATE),LocalDate.now());
            if(step<STEPS-1){step++;render();return;}
            setBusy(true);
            status.loading("Criando seu perfil…");
            api.finish(name.getText().strip(),LocalDate.parse(birthday.getText().strip(),DATE),
                gender.getValue().code(),goal.getValue().code(),selected(habits),selected(interests),List.copyOf(photos))
                .whenComplete((unused,error)->Platform.runLater(()->{
                    setBusy(false);
                    if(error==null)completed.run();
                    else status.error(FriendCard.message(error));
                }));
        } catch(java.time.DateTimeException error) {
            status.error("Informe uma data válida no formato DD/MM/AAAA.");
        } catch(IllegalArgumentException error) {
            status.error(error.getMessage());
        }
    }

    private void choosePhoto() {
        if(busy)return;
        if(photos.size()>=5){status.info("Você já selecionou cinco fotos.");return;}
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
            photos.add(photo);
            refreshPhotos();
            status.clear();
        }));
    }

    private void refreshPhotos() {
        previews.getChildren().clear();
        for(int i=0;i<photos.size();i++){
            final int index=i;
            var view=new ImageView();
            view.setFitWidth(88);
            view.setFitHeight(88);
            view.setPreserveRatio(true);
            try{view.setImage(new Image(new ByteArrayInputStream(PhotoCodec.validated(photos.get(i))),88,88,true,true));}
            catch(Exception ignored){}
            var remove=new Button("Remover");
            remove.getStyleClass().add("secondary-button");
            remove.setOnAction(event->{if(!busy){photos.remove(index);refreshPhotos();}});
            var slot=new VBox(6,view,new Label(i==0?"Principal":"Foto "+(i+1)),remove);
            slot.setAlignment(Pos.CENTER);
            previews.getChildren().add(slot);
        }
    }

    private void setBusy(boolean value) {
        busy=value;
        panel.setDisable(value);
        back.setDisable(value||step==0);
        next.setDisable(value);
        exit.setDisable(value);
    }

    private record Option(String code,String label) {
        @Override public String toString(){return label;}
    }
}
