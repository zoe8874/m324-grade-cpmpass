TARGETS := test clean coverage linting eslint checkstyle pmd spotbugs frontend-ci pages
.PHONY: $(TARGETS) compose-check
$(TARGETS):
	$(MAKE) -C m324-grade-compass-main $@

compose-check:
	docker compose -f deploy/compose.yaml config --quiet
