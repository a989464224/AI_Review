FROM docker.elastic.co/elasticsearch/elasticsearch:8.13.4

# IK 分词器版本必须与 ES 版本逐位严格匹配（8.13.4）
RUN bin/elasticsearch-plugin install --batch \
    https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.13.4.zip
