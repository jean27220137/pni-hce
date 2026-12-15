FROM grafana/k6:latest
USER root
RUN mkdir -p /home/k6/tests/load/results /home/k6/tests/load/data \
    && chown -R k6:k6 /home/k6
COPY --chown=k6:k6 tests/load/ /home/k6/tests/load/
COPY --chown=k6:k6 infra/deploy/k6-entrypoint.sh /home/k6/entrypoint.sh
RUN chmod +x /home/k6/entrypoint.sh
USER k6
WORKDIR /home/k6
ENTRYPOINT ["/home/k6/entrypoint.sh"]
