VERSION := $(shell git rev-parse HEAD)
REPO := SECRET
SCALA_VERSION := $(shell grep -e '^[[:space:]]\+val scala = ' build.sbt | cut -d '"' -f2)

.PHONY: login docker-build push

login:
	aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin "196823012191.dkr.ecr.us-east-1.amazonaws.com"

docker-build:
	@docker buildx build \
		--platform linux/amd64 \
		--build-arg TARGET=writer \
		--build-arg VERSION=$(VERSION) \
		--build-arg SCALA_VERSION=$(SCALA_VERSION) \
		-t $(REPO):writer-$(VERSION) .
	@docker buildx build \
		--platform linux/amd64 \
		--build-arg TARGET=reader \
		--build-arg VERSION=$(VERSION) \
		--build-arg SCALA_VERSION=$(SCALA_VERSION) \
		-t $(REPO):reader-$(VERSION) .

push: login docker-build
	@docker push $(REPO):writer-$(VERSION)
	@docker push $(REPO):reader-$(VERSION)
