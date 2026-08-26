import { handleLiveTelemetry, handleAudioGeneration } from "../worker";
import * as admin from "firebase-admin";

jest.mock("firebase-admin", () => ({
  database: jest.fn(() => ({
    ref: jest.fn(() => ({
      set: jest.fn().mockResolvedValue(true),
      update: jest.fn().mockResolvedValue(true),
    })),
  })),
}));

jest.mock("firebase-functions/v2/pubsub", () => ({
  onMessagePublished: jest.fn((topic, handler) => handler),
}));

jest.mock("../dataconnect", () => ({
  executeMutation: jest.fn().mockResolvedValue({}),
}));

describe("worker.ts - Pub/Sub Consumers", () => {
  afterEach(() => {
    jest.clearAllMocks();
  });

  describe("handleLiveTelemetry", () => {
    it("should process live-telemetry-tasks messages", async () => {
      // Mock CloudEvent
      const mockEvent = {
        data: {
          message: {
            json: {
              sessionId: "session123",
              event: "coordinates_update",
              payload: { x: 10, y: 20 },
              uid: "user123",
            },
          },
        },
      };

      // Call the exported handler
      await (handleLiveTelemetry as any)(mockEvent);

      // Verify that it interacts with RTDB or SQL
      expect(admin.database).toHaveBeenCalled();
    });
  });

  describe("handleAudioGeneration", () => {
    it("should process audio-generation-tasks messages", async () => {
      const mockEvent = {
        data: {
          message: {
            json: {
              taskId: "task123",
              prompt: "Generate an upbeat pop track",
              uid: "user123",
              type: "music_generation",
            },
          },
        },
      };

      await (handleAudioGeneration as any)(mockEvent);

      // Verify it updates RTDB status
      expect(admin.database).toHaveBeenCalled();
      // Should ideally update task status to "processing" and then "completed"
    });
  });
});
