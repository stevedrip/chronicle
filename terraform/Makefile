# IMPORTANT: Do not run this Makefile directly. Run it from one of the N-ROLE directories.

.PHONY: init bootstrap planfile.staging planfile.production deploy-staging deploy-production staging production

VERSION := $(shell git rev-parse HEAD)

init:
	@terraform init

# For running the first time you set up terraform.
bootstrap:
	@terraform workspace new staging || true
	@terraform workspace new production || true
	@terraform workspace select staging

planfile.staging: init
	@terraform workspace select staging
	@terraform plan -var "app_version=$(VERSION)" -out planfile.staging

planfile.production: init
	@terraform workspace select production
	@terraform plan -var "app_version=$(VERSION)" -out planfile.production

apply-staging: init
	@terraform workspace select staging
	@echo "Updating Service Definition"
	@terraform apply planfile.staging

apply-production: init
	@terraform workspace select production
	@echo "Updating Service Definition"
	@terraform apply planfile.production

staging: planfile.staging apply-staging
production: planfile.production apply-production
