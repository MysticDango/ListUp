package com.ifsc.tarefas.services;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.ifsc.tarefas.model.Prioridade;
import com.ifsc.tarefas.model.Status;
import com.ifsc.tarefas.model.Tarefa;
import com.ifsc.tarefas.auth.RequestAuth;
import com.ifsc.tarefas.repository.TarefaRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/templates")
public class TemplateServices {
    private final TarefaRepository tarefaRepository;

    public TemplateServices(TarefaRepository tarefaRepository) {
        this.tarefaRepository = tarefaRepository;
    }

    private int getPrioridadePeso(Prioridade p) {
        return switch (p) {
            case ALTA -> 1;
            case MEDIA -> 2;
            case BAIXA -> 3;
        };
    }

    @GetMapping("/listar")
    String listarTarefas(Model model,
            @RequestParam(required = false) String titulo,
            @RequestParam(required = false) String responsavel,
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) Prioridade prioridade,
            HttpServletRequest req) {

        String user = RequestAuth.getUser(req);
        String role = RequestAuth.getRole(req);

        if (user == null) {
            return "redirect:/login";
        }

        var tarefas = "ADMIN".equals(role) ? tarefaRepository.findAll() : tarefaRepository.findByResponsavel(user);

        // filtros opcionais
        if (titulo != null && !titulo.trim().isEmpty()) {
            tarefas = tarefas.stream()
                    .filter(t -> t.getTitulo().toLowerCase().contains(titulo.toLowerCase()))
                    .toList();
        }

        if (responsavel != null && !responsavel.trim().isEmpty()) {
            tarefas = tarefas.stream()
                    .filter(t -> t.getResponsavel().toLowerCase().contains(responsavel.toLowerCase()))
                    .toList();
        }

        if (status != null) {
            tarefas = tarefas.stream()
                    .filter(t -> t.getStatus() == status)
                    .toList();
        }

        if (prioridade != null) {
            tarefas = tarefas.stream()
                    .filter(t -> t.getPrioridade() == prioridade)
                    .toList();
        }

        tarefas = tarefas.stream()
                .sorted((a, b) -> {
                    if (a.getStatus() == Status.CONCLUIDA && b.getStatus() != Status.CONCLUIDA)
                        return 1;
                    if (a.getStatus() != Status.CONCLUIDA && b.getStatus() == Status.CONCLUIDA)
                        return -1;
                    return Integer.compare(getPrioridadePeso(a.getPrioridade()), getPrioridadePeso(b.getPrioridade()));
                })
                .toList();

        model.addAttribute("tarefas", tarefas);
        model.addAttribute("listaPrioridade", Prioridade.values());
        model.addAttribute("listaStatus", Status.values());

        model.addAttribute("titulo", titulo);
        model.addAttribute("status", status);
        model.addAttribute("responsavel", responsavel);
        model.addAttribute("prioridade", prioridade);

        return "lista";
    }

    @GetMapping("/nova-tarefa")
    String novaTarefa(Model model) {
        model.addAttribute("tarefa", new Tarefa());
        model.addAttribute("prioridades", Prioridade.values());
        model.addAttribute("listaStatus", Status.values());

        return "nova-tarefa";
    }

    @PostMapping("/salvar")
    String salvar(@Valid @ModelAttribute("tarefa") Tarefa tarefa, BindingResult br, Model model,
            RedirectAttributes ra, HttpServletRequest req) {

        if (br.hasErrors()) {
            model.addAttribute("tarefa", tarefa);
            model.addAttribute("prioridades", Prioridade.values());
            model.addAttribute("listaStatus", Status.values());
            model.addAttribute("erros", "Erro ao salvar tarefa, preencha os campos corretamente.");
            return "nova-tarefa";
        }

        String user = RequestAuth.getUser(req);
        tarefa.setResponsavel(user);

        tarefaRepository.save(tarefa);

        ra.addFlashAttribute("sucesso", "Tarefa salva com sucesso!");
        return "redirect:/templates/listar";
    }

    @PostMapping("/{id}/excluir")
    String excluir(@PathVariable Long id) {
        tarefaRepository.deleteById(id);
        return "redirect:/templates/listar";
    }

    @GetMapping("/{id}/editar-tarefa")
    String editar(@PathVariable Long id, Model model) {
        var tarefa = tarefaRepository.findById(id).orElse(null);
        if (tarefa == null) {
            return "redirect:/templates/listar";
        }
        model.addAttribute("tarefa", tarefa);
        model.addAttribute("prioridades", Prioridade.values());
        model.addAttribute("listaStatus", Status.values());
        return "editar-tarefa";
    }

    @PostMapping("/{id}/concluir")
    public String concluirTarefa(@PathVariable Long id, RedirectAttributes ra) {

        Tarefa tarefa = tarefaRepository.findById(id).orElse(null);

        if (tarefa != null) {
            tarefa.setStatus(Status.CONCLUIDA);
            tarefaRepository.save(tarefa);
            ra.addFlashAttribute("sucesso", "Tarefa concluída!");
        } else {
            ra.addFlashAttribute("erro", "Tarefa não encontrada.");
        }

        return "redirect:/templates/listar";
    }

}