package ie.dbs.cafebooking.table;

import ie.dbs.cafebooking.common.BusinessRuleException;
import ie.dbs.cafebooking.common.FormErrors;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Staff can view tables; only admins can change them.
 * Protected twice: by URL rules in SecurityConfig and by @PreAuthorize here
 * (defence in depth - if one rule is changed by mistake the other still applies).
 */
@Controller
@RequestMapping("/tables")
public class CafeTableController {

    private final CafeTableService tableService;

    public CafeTableController(CafeTableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    public String listTables(Model model) {
        model.addAttribute("tables", tableService.getAllTables());
        return "table/list";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("tableForm", new TableForm());
        addFormOptions(model);
        return "table/form";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public String createTable(@Valid @ModelAttribute("tableForm") TableForm tableForm,
                              BindingResult bindingResult, Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            addFormOptions(model);
            return "table/form";
        }
        try {
            CafeTable saved = tableService.createTable(tableForm);
            redirectAttributes.addFlashAttribute("successMessage", "Table " + saved.getTableNumber() + " added");
            return "redirect:/tables";
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            addFormOptions(model);
            return "table/form";
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        model.addAttribute("tableForm", TableForm.fromEntity(tableService.getTable(id)));
        model.addAttribute("tableId", id);
        addFormOptions(model);
        return "table/form";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}")
    public String updateTable(@PathVariable Long id,
                              @Valid @ModelAttribute("tableForm") TableForm tableForm,
                              BindingResult bindingResult, Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("tableId", id);
            addFormOptions(model);
            return "table/form";
        }
        try {
            tableService.updateTable(id, tableForm);
            redirectAttributes.addFlashAttribute("successMessage", "Table updated");
            return "redirect:/tables";
        } catch (BusinessRuleException ex) {
            FormErrors.apply(ex, bindingResult);
            model.addAttribute("tableId", id);
            addFormOptions(model);
            return "table/form";
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/delete")
    public String deleteTable(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            tableService.deleteTable(id);
            redirectAttributes.addFlashAttribute("successMessage", "Table deleted");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/tables";
    }

    private void addFormOptions(Model model) {
        model.addAttribute("areas", TableArea.values());
    }
}
