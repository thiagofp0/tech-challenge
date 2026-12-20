package com.techchallenge.autorepair.infrastructure.controllers;

import com.techchallenge.autorepair.core.application.QuoteReview;
import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.DecideQuoteCommand;
import com.techchallenge.autorepair.core.domain.commands.serviceorder.ReviewQuoteCommand;
import com.techchallenge.autorepair.infrastructure.mappers.QuoteDecisionMapper;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Páginas de decisão do orçamento, abertas pelo cliente a partir dos links do e-mail
 * (ADR-0010, ADR-0026, ADR-0027). São públicas: o token de decisão do link é a credencial
 * do cliente, que não tem login.
 * <ul>
 * <li>{@code GET}: mostra o resumo do orçamento e o botão de confirmar. Não decide nada,
 * para um leitor de e-mail que abre os links sozinho não aprovar nem reprovar o
 * orçamento.</li>
 * <li>{@code POST} (o botão): registra a decisão e redireciona ao {@code GET}, que passa a
 * mostrar o orçamento decidido. Recarregar a página não envia a decisão de novo.</li>
 * </ul>
 * Páginas HTML para o navegador, fora da documentação da API JSON. Os erros também viram
 * páginas, no {@link QuoteDecisionExceptionHandler}.
 */
@Hidden
@Controller
@RequestMapping(QuoteDecisionController.PATH)
public class QuoteDecisionController {

	/** Caminho dos links de decisão, montados no e-mail do orçamento. */
	public static final String PATH = "/quote-decisions/{token}";

	/** Parâmetro com a decisão: {@code APPROVED} ou {@code REJECTED}, os valores do {@code QuoteStatus}. */
	public static final String DECISION_PARAM = "decision";

	static final String REVIEW_VIEW = "quote-decision/review";

	private final ServiceOrderApplication serviceOrderApplication;

	public QuoteDecisionController(ServiceOrderApplication serviceOrderApplication) {
		this.serviceOrderApplication = serviceOrderApplication;
	}

	@GetMapping
	public String review(@PathVariable String token,
			@RequestParam(name = DECISION_PARAM, required = false) String decision, Model model) {
		ReviewQuoteCommand command = QuoteDecisionMapper.toReviewCommand(token);
		QuoteReview review = serviceOrderApplication.reviewQuote(command);
		model.addAttribute("token", token);
		model.addAttribute("quote",
				QuoteDecisionMapper.toResponse(review, QuoteDecisionMapper.toRequestedDecision(decision)));
		return REVIEW_VIEW;
	}

	@PostMapping
	public RedirectView decide(@PathVariable String token,
			@RequestParam(name = DECISION_PARAM, required = false) String decision) {
		DecideQuoteCommand command = QuoteDecisionMapper.toDecideCommand(token, decision);
		serviceOrderApplication.decideQuote(command);
		RedirectView redirect = new RedirectView(PATH.replace("{token}", token), true);
		redirect.setStatusCode(HttpStatus.SEE_OTHER);
		return redirect;
	}

}
